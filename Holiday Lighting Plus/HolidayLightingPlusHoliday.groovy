/*
    Holiday Lighting Plus - Holiday  v1.0.3
    One holiday (dates and colors) for Holiday Lighting Plus.
    Based on Holiday Lighting by Mike Bishop (https://github.com/MikeBishop/hubitat-holiday)
    Copyright (c) 2022 Mike Bishop. Changes copyright (c) 2026 jdthomas24. MIT License, see LICENSE.
*/
import groovy.transform.Field
import java.time.*;
import java.time.format.DateTimeFormatter;
import static java.time.temporal.TemporalAdjusters.*;

definition (
    name: "Holiday Lighting Plus - Holiday", namespace: "jdthomas24", author: "jdthomas24",
    description: "One holiday for Holiday Lighting Plus",
    parent: "jdthomas24:Holiday Lighting Plus",
    importUrl: "https://raw.githubusercontent.com/jdthomas24/Hubitat-Apps-Drivers/main/Holiday%20Lighting%20Plus/HolidayLightingPlusHoliday.groovy",
    category: "Lighting",
    iconUrl: "",
    iconX2Url: ""
)

preferences {
    page(name: "mainPage")
}

Map mainPage() {
    state.colorIndices = state.colorIndices ?: [];
    if( settings["holidayPreset"] ) {
        applyPreset(settings["holidayPreset"], false);
        app.removeSetting("holidayPreset");
    }
    def valid = holidayIsValid();
    dynamicPage(name: "mainPage", title: holidayName ?: "New holiday", install: true, uninstall: true) {
        section() {
            paragraph rawHtml: true, pageCss() + (valid ? datesSummaryHtml() :
                messageHtml("warn", "fa-solid fa-exclamation-triangle", "Pick a holiday below, or give it a name and a date."))
            input "holidayPreset", "enum", title: "Pick a holiday (fills in the date for every year)",
                options: presetOptions(), submitOnChange: true, width: 6
            paragraph rawHtml: true, hintHtml("Holidays that move each year, like Thanksgiving or Easter, are worked out for you. " +
                "Your colors are kept if you already added some."), width: 6
            input "holidayName", "text", title: "Name", required: true, submitOnChange: true, width: 6
            if( holidayName && app.label != holidayName ) app.updateLabel(holidayName);
            input "holidaySpan", "bool", title: "Date range (more than one day)", defaultValue: false, submitOnChange: true, width: 6
            if( !holidaySpan ) {
                input "holidayDayBefore", "bool", title: "Also show the evening before (like Christmas Eve)",
                    defaultValue: false, submitOnChange: true
            }
        }
        (holidaySpan ? ["Start", "End"] : ["End"]).each { date ->
            section(title: "<b>${holidaySpan ? "${date} date" : "Date"}</b>") {
                dateInputs(date);
            }
        }
        section(title: "<b>Pattern</b>") {
            displayOptions("holiday");
        }
        state.colorIndices.eachWithIndex { color, index ->
            section(title: "<b>Color ${index + 1}</b>") {
                drawPicker("holidayColor${color}");
                input "deleteHolidayColor${color}", "button", width: 3,
                    title: "<i class='pi pi-trash mr-2' aria-hidden='true'></i>Remove",
                    inputClass: "app-ui-button app-ui-button-secondary"
            }
        }
        section() {
            if( !state.colorIndices ) paragraph rawHtml: true, hintHtml("Add at least one color.")
            input "addColor", "button", width: 4, title: "<i class='fa-regular fa-plus mr-2' aria-hidden='true'></i>Add color",
                inputClass: "app-ui-button app-ui-button-secondary"
            input "testHoliday", "button", width: 4, title: "<i class='pi pi-play mr-2' aria-hidden='true'></i>Test for 60 seconds",
                inputClass: "app-ui-button app-ui-button-primary"
            if( state.testNote ) {
                paragraph rawHtml: true, state.testNote
                state.remove("testNote");
            }
        }
    }
}

private String datesSummaryHtml() {
    def iso = holidayDatesIso();
    def fmt = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy");
    def when = iso ? (iso[0] == iso[1] ? LocalDate.parse(iso[0]).format(fmt) :
        "${LocalDate.parse(iso[0]).format(fmt)} to ${LocalDate.parse(iso[1]).format(fmt)}") : "";
    return messageHtml("success", "pi pi-calendar", "<b>${describeDates()}</b>" +
        (when ? "<div class='mt-1' style='font-size:14px;'>Next: ${when}</div>" : ""));
}

private String hintHtml(String text) {
    "<div class='text-color-secondary' style='font-size:14px;line-height:1.45;'>${text}</div>"
}

private String messageHtml(String tone, String icon, String text) {
    "<div class='p-message p-message-${tone} hlp-message flex align-items-center gap-2 border-round'>" +
        "<div class='flex-shrink-0'><i class='${icon} text-xl' aria-hidden='true'></i></div>" +
        "<div class='min-w-0 flex-1'>${text}</div></div>"
}

private dateInputs(String date) {
    def formatter = DateTimeFormatter.ofPattern("MMMM");
    def monthOptions = Month.values().collectEntries { [it.toString(), LocalDate.now().with(it).format(formatter)] }
    formatter = DateTimeFormatter.ofPattern("EEEE");
    def dayOptions = DayOfWeek.values().collectEntries { [it.toString(), LocalDate.now().with(it).format(formatter)] }
    def key = "holiday${date}";

    input "${key}Type", "enum", title: "Type", options: [
        (FIXED): "Fixed date (Dec 25)",
        (ORDINAL): "Weekday of a month (4th Thursday of November)",
        (SPECIAL): "Special (Easter, Passover, Rosh Hashanah)"
    ], submitOnChange: true, required: true
    def type = settings["${key}Type"];
    if( type == ORDINAL ) {
        input "${key}Ordinal", "enum", title: "Which", options: ORDINALS, width: 4, required: true, submitOnChange: true
        input "${key}Weekday", "enum", title: "Day", options: dayOptions, width: 4, required: true, submitOnChange: true
        input "${key}Month", "enum", title: "of", options: monthOptions, width: 4, required: true, submitOnChange: true
    }
    else if( type == FIXED ) {
        input "${key}Month", "enum", title: "Month", options: monthOptions, width: 6, required: true, submitOnChange: true
        if( settings["${key}Month"] ) {
            def numDays = Month.valueOf(unarray(settings["${key}Month"])).length(true);
            input "${key}Day", "number", title: "Day", range: "1..${numDays}", width: 6, required: true, submitOnChange: true
        }
    }
    else if( type == SPECIAL ) {
        input "${key}Special", "enum", title: "Day", options: SPECIALS, required: true, submitOnChange: true
    }
    if( type ) {
        input "${key}Offset", "number", title: "Shift by days (optional, - for before)", range: "-60..60", submitOnChange: true
    }
}

void installed() { initialize() }

void updated() { initialize() }

void uninstalled() { parent?.holidayChanged() }

void initialize() {
    state.colorIndices = state.colorIndices ?: [];
    if( holidayName && app.label != holidayName ) app.updateLabel(holidayName);
    parent?.holidayChanged();
}

void appButtonHandler(String btn) {
    if( btn == "addColor" ) {
        addColor();
    }
    else if( btn == "testHoliday" ) {
        state.testNote = colorMaps() ? messageHtml("info", "pi pi-play", "Testing on the lights for 60 seconds.") :
            messageHtml("warn", "fa-solid fa-exclamation-triangle", "Add a color first.");
        if( colorMaps() ) parent?.testHoliday(app.id);
    }
    else if( btn.startsWith("deleteHolidayColor") ) {
        def c = Integer.parseInt(btn.minus("deleteHolidayColor"));
        state.colorIndices.removeElement(c);
        app.removeSetting("holidayColor${c}");
    }
}

private Integer addColor(value = null) {
    def next = state.nextColorIndex ?: 0;
    def indices = state.colorIndices ?: [];
    indices << next;
    state.colorIndices = indices;
    state.nextColorIndex = next + 1;
    if( value != null ) app.updateSetting("holidayColor${next}", value.toString());
    return next;
}

// #region Called by the parent

Boolean holidayIsValid() {
    return holidayName && dateIsValid("holidayEnd") && (!holidaySpan || dateIsValid("holidayStart"));
}

// [start, end] as ISO dates for the current or next occurrence, before any time-of-day adjustment.
List holidayDatesIso() {
    if( !holidayIsValid() ) return [];
    try {
        def today = LocalDate.now();
        def y = today.getYear();
        def start = holidayDate("Start", y);
        def end = holidayDate("End", y);
        if( !start || !end ) return [];
        if( end.isBefore(start) ) {
            if( today.isBefore(end) ) start = holidayDate("Start", y - 1);
            else end = holidayDate("End", y + 1);
        }
        if( end.isBefore(today) ) {
            start = holidayDate("Start", start.getYear() + 1);
            end = holidayDate("End", end.getYear() + 1);
        }
        return [start.toString(), end.toString()];
    }
    catch( Exception ex ) {
        log.error "${app.label}: date error ${ex}";
        return [];
    }
}

List colorMaps() {
    return (state.colorIndices ?: []).collect{ colorMapFor(settings["holidayColor${it}"]) }
        .findAll{ it && it.containsKey("hue") && it.containsKey("saturation") && it.containsKey("level") };
}

Map displaySettings() {
    return [
        alignment: settings["holidayAlignment"] == null ? true : settings["holidayAlignment"],
        rotation: settings["holidayRotation"] ?: STATIC,
        stagger: settings["holidayStagger"] ?: false
    ];
}

String describeDates() {
    def parts = (holidaySpan ? ["Start", "End"] : ["End"]).collect{ describeDate(it) };
    def text = parts.join(" through ");
    if( !holidaySpan && holidayDayBefore == true ) text += ", plus the evening before";
    return text;
}

def importId() { state.importId }

// Called by the parent's "Add holidays from a list".
void importPreset(String key) {
    applyPreset(key, true);
}

// Sets name, dates and pattern from the catalog. Colors are replaced only on import or when there are none yet.
private void applyPreset(String key, Boolean replaceColors) {
    def p = PRESETS[key];
    if( !p ) return;
    app.updateSetting("holidayName", p.name);
    app.updateLabel(p.name);
    app.updateSetting("holidaySpan", p.start != null);
    app.updateSetting("holidayDayBefore", false);
    [Start: p.start, End: p.end].each { d, spec ->
        if( spec ) setDateSpec("holiday${d}", spec);
    }
    if( replaceColors || !colorMaps() ) {
        state.colorIndices = [];
        state.nextColorIndex = 0;
        p.colors.each { name -> addColor(COLORS[name]) };
        app.updateSetting("holidayRotation", p.pattern);
        app.updateSetting("holidayAlignment", true);
        app.updateSetting("holidayStagger", p.pattern == RANDOM);
    }
    state.importId = key;
}

private void setDateSpec(String key, Map spec) {
    ["Month", "Day", "Ordinal", "Weekday", "Special"].each { app.removeSetting("${key}${it}") };
    app.updateSetting("${key}Type", spec.t);
    if( spec.t == SPECIAL ) app.updateSetting("${key}Special", spec.s);
    else app.updateSetting("${key}Month", spec.m);
    if( spec.t == FIXED ) app.updateSetting("${key}Day", spec.d);
    if( spec.t == ORDINAL ) {
        app.updateSetting("${key}Ordinal", spec.o);
        app.updateSetting("${key}Weekday", spec.w);
    }
    app.updateSetting("${key}Offset", spec.off ?: 0);
}

// Picker options in calendar order, with how each date is worked out.
private List presetOptions() {
    PRESETS.collect { k, p ->
        def when = (p.start ? "${specText(p.start)} to ${specText(p.end)}" : specText(p.end));
        [(k): "${p.name} (${when})"]
    }
}

private String specText(Map spec) {
    def pre = "";
    if( spec.off ) pre = "${Math.abs(spec.off)} day${Math.abs(spec.off) > 1 ? "s" : ""} ${spec.off > 0 ? "after" : "before"} ";
    if( spec.t == SPECIAL ) return pre + SPECIALS[spec.s];
    def month = Month.valueOf(spec.m).getDisplayName(java.time.format.TextStyle.FULL, Locale.US);
    if( spec.t == ORDINAL ) {
        def day = DayOfWeek.valueOf(spec.w).getDisplayName(java.time.format.TextStyle.FULL, Locale.US);
        return pre + "${ORDINALS[spec.o]} ${day} of ${month}";
    }
    return pre + "${month.take(3)} ${spec.d}";
}

// Built-in holidays. Lists in the parent refer to these keys.
@Field static final Map PRESETS = [
    newYearsDay:     [name: "New Year's Day", end: [t: "fixed", m: "JANUARY", d: 1], colors: ["White", "Amber"], pattern: "random"],
    epiphany:        [name: "Epiphany", end: [t: "fixed", m: "JANUARY", d: 6], colors: ["Amber", "Purple"], pattern: "static"],
    mlkDay:          [name: "Martin Luther King Jr. Day", end: [t: "ordinal", m: "JANUARY", o: "3", w: "MONDAY"], colors: ["Red", "White", "Blue"], pattern: "static"],
    valentines:      [name: "Valentine's Day", end: [t: "fixed", m: "FEBRUARY", d: 14], colors: ["Red", "Pink", "Raspberry"], pattern: "random"],
    presidentsDay:   [name: "Presidents Day", end: [t: "ordinal", m: "FEBRUARY", o: "3", w: "MONDAY"], colors: ["Red", "White", "Blue"], pattern: "random"],
    mardiGras:       [name: "Mardi Gras", end: [t: "special", s: "easter", off: -47], colors: ["Purple", "Green", "Yellow"], pattern: "random"],
    ashWednesday:    [name: "Ash Wednesday", end: [t: "special", s: "easter", off: -46], colors: ["Purple"], pattern: "static"],
    stPatricks:      [name: "St. Patrick's Day", end: [t: "fixed", m: "MARCH", d: 17], colors: ["Green", "Pastel Green"], pattern: "static"],
    palmSunday:      [name: "Palm Sunday", end: [t: "special", s: "easter", off: -7], colors: ["Green"], pattern: "static"],
    holyWeek:        [name: "Holy Week", start: [t: "special", s: "easter", off: -7], end: [t: "special", s: "easter", off: -1], colors: ["Purple"], pattern: "static"],
    goodFriday:      [name: "Good Friday", end: [t: "special", s: "easter", off: -2], colors: ["Red"], pattern: "static"],
    easter:          [name: "Easter", end: [t: "special", s: "easter"], colors: ["White", "Amber"], pattern: "static"],
    passover:        [name: "Passover", start: [t: "special", s: "passover", off: -1], end: [t: "special", s: "passover", off: 7], colors: ["Blue", "White"], pattern: "static"],
    cincoDeMayo:     [name: "Cinco de Mayo", end: [t: "fixed", m: "MAY", d: 5], colors: ["Green", "White", "Red"], pattern: "random"],
    mothersDay:      [name: "Mother's Day", end: [t: "ordinal", m: "MAY", o: "2", w: "SUNDAY"], colors: ["Pink", "Magenta"], pattern: "static"],
    memorialDay:     [name: "Memorial Day", end: [t: "ordinal", m: "MAY", o: "-1", w: "MONDAY"], colors: ["Red", "White", "Blue"], pattern: "static"],
    pentecost:       [name: "Pentecost", end: [t: "special", s: "easter", off: 49], colors: ["Red"], pattern: "static"],
    prideMonth:      [name: "Pride Month", start: [t: "fixed", m: "JUNE", d: 1], end: [t: "fixed", m: "JUNE", d: 30], colors: ["Red", "Orange", "Yellow", "Green", "Blue", "Purple"], pattern: "sequential"],
    fathersDay:      [name: "Father's Day", end: [t: "ordinal", m: "JUNE", o: "3", w: "SUNDAY"], colors: ["Blue", "Sky Blue"], pattern: "static"],
    juneteenth:      [name: "Juneteenth", end: [t: "fixed", m: "JUNE", d: 19], colors: ["Red", "White", "Blue"], pattern: "random"],
    independenceDay: [name: "Independence Day", end: [t: "fixed", m: "JULY", d: 4], colors: ["Red", "White", "Blue"], pattern: "random"],
    laborDay:        [name: "Labor Day", end: [t: "ordinal", m: "SEPTEMBER", o: "1", w: "MONDAY"], colors: ["Red", "White", "Blue"], pattern: "static"],
    roshHashanah:    [name: "Rosh Hashanah", end: [t: "special", s: "roshHashanah"], colors: ["Red", "White"], pattern: "static"],
    yomKippur:       [name: "Yom Kippur", end: [t: "special", s: "roshHashanah", off: 9], colors: ["White"], pattern: "static"],
    halloween:       [name: "Halloween", end: [t: "fixed", m: "OCTOBER", d: 31], colors: ["Orange", "Purple"], pattern: "random"],
    veteransDay:     [name: "Veterans Day", end: [t: "fixed", m: "NOVEMBER", d: 11], colors: ["Red", "White", "Blue"], pattern: "static"],
    thanksgiving:    [name: "Thanksgiving", end: [t: "ordinal", m: "NOVEMBER", o: "4", w: "THURSDAY"], colors: ["Orange", "Amber"], pattern: "static"],
    christmasSeason: [name: "Christmas Season", start: [t: "ordinal", m: "NOVEMBER", o: "4", w: "THURSDAY", off: 1], end: [t: "fixed", m: "DECEMBER", d: 26], colors: ["Red", "Green", "White"], pattern: "random"],
    christmasEve:    [name: "Christmas Eve", end: [t: "fixed", m: "DECEMBER", d: 24], colors: ["Red", "Green", "Warm White"], pattern: "random"],
    christmas:       [name: "Christmas Day", end: [t: "fixed", m: "DECEMBER", d: 25], colors: ["Red", "Green"], pattern: "random"],
    newYearsEve:     [name: "New Year's Eve", end: [t: "fixed", m: "DECEMBER", d: 31], colors: ["White", "Amber", "Purple"], pattern: "random"]
]

// Fills this holiday from one of the parent's built-in lists.
// #endregion

// #region Dates

private Boolean dateIsValid(String key) {
    def type = settings["${key}Type"];
    if( !(type in [ORDINAL, FIXED, SPECIAL]) ) return false;
    if( type == SPECIAL ) return settings["${key}Special"] in SPECIALS.keySet();
    if( settings["${key}Month"] == null ) return false;
    if( type == ORDINAL ) return settings["${key}Ordinal"] && settings["${key}Weekday"];
    return settings["${key}Day"] != null;
}

private LocalDate holidayDate(String dateType, int year) {
    if( dateType == "Start" && !holidaySpan ) {
        def end = holidayDate("End", year);
        return holidayDayBefore == true ? end?.minusDays(1) : end;
    }
    def key = "holiday${dateType}";
    def type = settings["${key}Type"];
    def month = unarray(settings["${key}Month"]);
    LocalDate result;
    switch( type ) {
        case FIXED:
            result = LocalDate.of(year, Month.valueOf(month), settings["${key}Day"] as Integer);
            break;
        case ORDINAL:
            result = LocalDate.of(year, Month.valueOf(month), 15)
                .with(dayOfWeekInMonth(Integer.parseInt(unarray(settings["${key}Ordinal"]).toString()),
                    DayOfWeek.valueOf(unarray(settings["${key}Weekday"]))));
            break;
        case SPECIAL:
            switch( unarray(settings["${key}Special"]) ) {
                case "easter": result = easterForYear(year); break;
                case "passover": result = passoverForYear(year); break;
                case "roshHashanah": result = roshHashanahForYear(year); break;
            }
            break;
    }
    if( result == null ) return null;
    return result.plusDays((settings["${key}Offset"] ?: 0) as Integer);
}

private String describeDate(String dateType) {
    def key = "holiday${dateType}";
    def text = "";
    def offset = (settings["${key}Offset"] ?: 0) as Integer;
    if( offset ) {
        def abs = Math.abs(offset);
        text += "${abs} day${abs > 1 ? "s" : ""} ${offset > 0 ? "after" : "before"} ";
    }
    def type = settings["${key}Type"];
    if( type == SPECIAL ) return text + SPECIALS[unarray(settings["${key}Special"])];
    def monthName = Month.valueOf(unarray(settings["${key}Month"])).getDisplayName(java.time.format.TextStyle.FULL, Locale.US);
    if( type == ORDINAL ) {
        def day = DayOfWeek.valueOf(unarray(settings["${key}Weekday"])).getDisplayName(java.time.format.TextStyle.FULL, Locale.US);
        return text + "${ORDINALS[unarray(settings["${key}Ordinal"]).toString()]} ${day} of ${monthName}";
    }
    return text + "${monthName} ${settings["${key}Day"]}";
}

private unarray(thing) {
    return thing instanceof List ? thing[0] : thing;
}

// #endregion

@Field static final Map ORDINALS = ["1": "First", "2": "Second", "3": "Third", "4": "Fourth", "5": "Fifth", "-1": "Last"]
@Field static final Map SPECIALS = ["easter": "Easter", "passover": "Passover", "roshHashanah": "Rosh Hashanah"]
@Field static final String ORDINAL = "ordinal";
@Field static final String FIXED = "fixed";
@Field static final String SPECIAL = "special";
@Field static final String STATIC = "static";
@Field static final String RANDOM = "random";
@Field static final String SEQUENTIAL = "sequential";
@Field static final String STAGGER = "Stagger";
@Field final static String ALIGNMENT = "Alignment"
@Field final static String ROTATION = "Rotation"
void debug(String msg) { if( parent?.debugEnabled() ) log.debug "${app.label}: ${msg}" }
void warn(String msg) { log.warn "${app.label}: ${msg}" }


private displayOptions(prefix) {
    input "${prefix}${ROTATION}", "enum", title: "Color pattern", width: 4, options: [
        (STATIC): "Static (set once)",
        (RANDOM): "Random (shuffle)",
        (SEQUENTIAL): "Sequential (step in order)"
    ], defaultValue: STATIC, submitOnChange: true
    input "${prefix}${ALIGNMENT}", "bool", title: "Different colors on different lights",
        width: 4, submitOnChange: true, defaultValue: true
    def stagger = settings[prefix + STAGGER];
    input prefix + STAGGER, "bool",
        title: "Change lights ${maybeBold("together", !stagger)} or ${maybeBold("one at a time", stagger)}",
        width: 4, submitOnChange: true
    if( settings["${prefix}${ALIGNMENT}"] == false && (settings["${prefix}${ROTATION}"] ?: STATIC) == STATIC ) {
        paragraph "With one color on all lights and Static, only the first color is used."
    }
}

private static easterForYear(int Y) {
        float A, B, C, P, Q, M, N, D, E;

        // All calculations done
        // on the basis of
        // Gauss Easter Algorithm
        //
        // Taken from https://www.geeksforgeeks.org/how-to-calculate-the-easter-date-for-a-given-year-using-gauss-algorithm/
        A = Y % 19;
        B = Y % 4;
        C = Y % 7;
        P = (float)Math.floor(Y / 100);
        Q = (float)Math.floor(
            (13 + 8 * P) / 25);
        M = (15 - Q + P - P / 4) % 30;
        N = (4 + P - P / 4) % 7;
        D = (19 * A + M) % 30;
        E = (2 * B + 4 * C + 6 * D + N) % 7;
        int days = (int)(22 + D + E);

        // A corner case,
        // when D is 29
        if ((D == 29) && (E == 6)) {
            return LocalDate.of(Y, 4, 19);
        }
        // Another corner case,
        // when D is 28
        else if ((D == 28) && (E == 6)) {
            return LocalDate.of(Y, 4, 18);
        }
        else {

            // If days > 31, move to April
            // April = 4th Month
            if (days > 31) {
                return LocalDate.of(Y, 4, days-31);
            }
            // Otherwise, stay on March
            // March = 3rd Month
            else {
                return LocalDate.of(Y, 3, days);
            }
        }
}

private static LocalDate passoverForYear(int Y) {
    // Taken from https://webspace.science.uu.nl/~gent0113/easter/easter_text2a.htm
    int MH, DH;
    float A,B,P,S,Q,R,C,DMH;

    A = (12*Y + 12) % 19;
    B = Y % 4;
    S = (5*(1979335 - 313*Y)+(765433 * A))/492480 + B/4;
    Q = (float) Math.floor(S);
    R = S - Q;
    C = (Q + 3*Y + 5*B + 1) % 7;

    float diff_jg = (float) Math.floor(Y/100) - (float) Math.floor(Y/400)-2;

    DMH = Q + diff_jg + 92;
    P = 0;
    if((C == 2) || (C == 4) || (C == 6)) P=1;           // because of Adu
    if((C == 1) && (A > 6) && (R > 1366/2160)) P=2;     // because of Gatarad
    if((C == 0) && (A > 11) && (R > 23268/25920)) P=1;  // because of Batu Thakpad

    DMH += P;
    MH = (int) Math.floor((DMH - 62)/30.6);
    DH = (int) Math.floor(DMH - 62 - 30.6*MH) + 1;
    MH += 2;

    return LocalDate.of(Y, MH, 1).plusDays(DH - 1);
}

private static LocalDate roshHashanahForYear(int year) {
    // Taken from https://quasar.as.utexas.edu/BillInfo/ReligiousCalendars.html
    int Y = year - 1900;
    int G = year % 19 + 1;
    int S = (11*G - 6) % 30;

    double nPlusFrac = 6.057778996 + 1.554241797*((12*G) % 19) + 0.25*(Y%4) - 0.003177794*Y;

    int N = (int) Math.floor(nPlusFrac);
    double fraction = nPlusFrac - N;

    LocalDate tentative = LocalDate.of(year, Month.SEPTEMBER, 1).plusDays(N - 1);

    switch(tentative.getDayOfWeek()) {
        case DayOfWeek.SUNDAY:
        case DayOfWeek.WEDNESDAY:
        case DayOfWeek.FRIDAY:
            return tentative.plusDays(1);
        case DayOfWeek.MONDAY:
            return tentative.plusDays((fraction > 0.898 && (12 * G) % 19 > 11) ? 1 : 0);
        case DayOfWeek.TUESDAY:
            return tentative.plusDays((fraction > 0.633 && (12 * G) % 19 > 6) ? 2 : 0);
        default:
            return tentative;
    }
}

// #endregion

// #region Shared look (same in both apps)

private String pageCss() {
    """<style>
  #formApp .hrefElem > .state-incomplete-text, #formApp .hrefElem > .state-complete-text { font-size: 14px !important; }
  .hlp-heading { font-size: 16px; }
  .p-message.hlp-message { padding: 0.75rem !important; margin: 0; border: 0 !important; }
  .hlp-message .text-color-secondary, .hlp-message .hub-text-link, .hlp-message .hub-text-warning,
  .hlp-message .hub-text-success, .hlp-message .hub-text-danger { color: inherit !important; }
  .hlp-summary { overflow-wrap: anywhere; }
  .hlp-swatch-input { width: 100%; height: 42px; border: 1px solid var(--surface-border, rgba(0,0,0,.12)); border-radius: 4px; padding: 2px; background: transparent; cursor: pointer; }
  @media (max-width: 37.5rem) { .hlp-summary { flex-direction: column; align-items: flex-start !important; } }
  :root:not(:has([data-hubitat-app-ui-semantics="1"])) #formApp .hub-text-link { color: var(--hubitat-link-color, #1565c0) !important; }
  :root:not(:has([data-hubitat-app-ui-semantics="1"])) #formApp .hub-text-success { color: var(--hubitat-success-color, #356700) !important; }
  :root:not(:has([data-hubitat-app-ui-semantics="1"])) #formApp .hub-text-warning { color: var(--hubitat-warning-color, #8a5a00) !important; }
  :root:not(:has([data-hubitat-app-ui-semantics="1"])) #formApp .hub-text-danger { color: var(--hubitat-validation-color, #b71c1c) !important; }
  :root:not(:has([data-hubitat-app-ui-semantics="1"])) #formApp .app-ui-links .hrefElem { color: var(--hubitat-link-color, #1565c0) !important; }
  :root:not(:has([data-hubitat-app-ui-semantics="1"])) #formApp .app-ui-links .hrefElem > .state-incomplete-text,
  :root:not(:has([data-hubitat-app-ui-semantics="1"])) #formApp .app-ui-links .hrefElem > .state-complete-text { color: var(--text-color-secondary, #616161); }
  :root:not(:has([data-hubitat-app-ui-semantics="1"])) #formApp button.mdl-button.app-ui-button { background: var(--hubitat-control-background, rgba(158,158,158,.2)); color: var(--hubitat-control-text, #363636); border: 1px solid transparent; border-radius: 4px; box-shadow: 0 2px 2px rgba(0,0,0,.14); }
  :root:not(:has([data-hubitat-app-ui-semantics="1"])) #formApp button.mdl-button.app-ui-button-primary { background: var(--hubitat-brand-background, #81bc00); color: var(--hubitat-on-brand, #fff); }
  :root:not(:has([data-hubitat-app-ui-semantics="1"])) #formApp button.mdl-button.app-ui-button-secondary { background: var(--surface-card, #fff); color: var(--hubitat-link-color, #1565c0); border-color: var(--hubitat-control-border, #b0bec5); box-shadow: none; }
  :root:not(:has([data-hubitat-app-ui-semantics="1"])) #formApp button.mdl-button.app-ui-button-danger { background: var(--hubitat-danger-background, #d32f2f); color: var(--hubitat-on-danger, #fff); }
  :root:not(:has([data-hubitat-app-ui-semantics="1"])) #formApp .app-ui-navigation .hrefElem { background: transparent; color: var(--hubitat-link-color, #1565c0) !important; border: 0; border-left: 3px solid transparent; border-radius: 0; box-shadow: none; padding: 12px; font-family: inherit; font-size: 16px; }
  :root:not(:has([data-hubitat-app-ui-semantics="1"])) #formApp .app-ui-navigation .hrefElem::before { display: none; }
  :root:not(:has([data-hubitat-app-ui-semantics="1"])) #formApp .app-ui-navigation .hrefElem:has(.app-ui-navigation-selected) { background: var(--hubitat-selection-background, #eaf2fc); border-left-color: var(--hubitat-link-color, #1565c0); font-weight: 600; }
</style>"""
}

private String maybeBold(String text, Boolean bold) {
    bold ? "<b>${text}</b>" : text
}

// Swatch (browser color picker), preset list and the color setting itself. The swatch writes into the
// setting with an inline handler, since script tags don't run in the newer UI; presets work without it.
private drawPicker(String key) {
    def presetKey = "${key}Preset";
    def preset = settings[presetKey];
    if( preset ) {
        if( COLORS[preset] ) app.updateSetting(key, COLORS[preset].toString());
        app.removeSetting(presetKey);
    }
    def map = (preset && COLORS[preset]) ? COLORS[preset] : colorMapFor(settings[key]);
    paragraph rawHtml: true, colorInputHtml(key, map ? HSVtoRGB(map) : "#ffffff"), width: 2
    input presetKey, "enum", title: "Preset", options: COLORS.keySet().findAll{ COLORS[it] }.toList(),
        submitOnChange: true, width: 4
    input key, "COLOR_MAP", title: "Color (hue, saturation, level)", required: true,
        defaultValue: COLORS["White"], submitOnChange: true, width: 6
}

private String colorInputHtml(String key, String hex) {
    def js = "var h=this.value,r=parseInt(h.substr(1,2),16)/255,g=parseInt(h.substr(3,2),16)/255,b=parseInt(h.substr(5,2),16)/255," +
        "mx=Math.max(r,g,b),mn=Math.min(r,g,b),d=mx-mn,hu=0;" +
        "if(d){hu=mx==r?(g-b)/d+(g<b?6:0):mx==g?(b-r)/d+2:(r-g)/d+4;hu/=6;}" +
        "var v='[hue:'+Math.round(hu*100)+', saturation:'+Math.round(mx?d/mx*100:0)+', level:'+Math.round(mx*100)+']';" +
        "var n='settings[" + key + "]';" +
        "var el=document.getElementById(n)||document.querySelector('[name=\"'+n+'\"]');" +
        "if(el){el.value=v;el.dispatchEvent(new Event('input',{bubbles:true}));el.dispatchEvent(new Event('change',{bubbles:true}));}";
    return "<div class='text-color-secondary mb-1' style='font-size:14px;'>Pick</div>" +
        "<input type='color' class='hlp-swatch-input' value='${hex}' onchange=\"${escAttr(js)}\">";
}

private String escAttr(String s) {
    s.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;").replace(">", "&gt;")
}

private String HSVtoRGB(Map hsv) {
    float s = (hsv?.saturation ?: 0) / 100, v = (hsv?.level ?: 0) / 100, h = (hsv?.hue ?: 0) / 100;
    float r, g, b;
    int i = (int) Math.floor(h * 6);
    float f = h * 6 - i, p = v * (1 - s), q = v * (1 - f * s), t = v * (1 - (1 - f) * s);
    switch( i % 6 ) {
        case 0: r = v; g = t; b = p; break;
        case 1: r = q; g = v; b = p; break;
        case 2: r = p; g = v; b = t; break;
        case 3: r = p; g = q; b = v; break;
        case 4: r = t; g = p; b = v; break;
        default: r = v; g = p; b = q;
    }
    return "#" + [r, g, b].collect{ String.format("%02x", (int) Math.round(it * 255)) }.join();
}

// Color settings hold Groovy map text like "[hue:82, saturation:100, level:100]".
private Map colorMapFor(value) {
    if( value instanceof Map ) return value;
    if( !value ) return null;
    try {
        return parseJson(value.toString().trim()
            .replaceAll(/(\w+)\s*:/, '"$1":')
            .replaceFirst(/^\[/, '{')
            .replaceFirst(/\]$/, '}'));
    }
    catch( Exception ex ) {
        warn("Ignoring invalid color ${value.inspect()}; re-select it to fix");
        return null;
    }
}

@Field static final Map COLORS = [
    "White": [hue: 0, saturation: 0, level: 100],
    "Warm White": [hue: 8, saturation: 35, level: 100],
    "Red": [hue: 0, saturation: 100, level: 100],
    "Brick Red": [hue: 4, saturation: 100, level: 100],
    "Safety Orange": [hue: 7, saturation: 100, level: 100],
    "Orange": [hue: 10, saturation: 100, level: 100],
    "Amber": [hue: 13, saturation: 100, level: 100],
    "Yellow": [hue: 16, saturation: 100, level: 100],
    "Pastel Green": [hue: 23, saturation: 56, level: 100],
    "Green": [hue: 33, saturation: 100, level: 100],
    "Turquoise": [hue: 47, saturation: 100, level: 100],
    "Aqua": [hue: 50, saturation: 100, level: 100],
    "Sky Blue": [hue: 53, saturation: 91, level: 100],
    "Navy Blue": [hue: 61, saturation: 100, level: 100],
    "Blue": [hue: 65, saturation: 100, level: 100],
    "Indigo": [hue: 73, saturation: 100, level: 100],
    "Purple": [hue: 77, saturation: 100, level: 100],
    "Magenta": [hue: 82, saturation: 100, level: 100],
    "Pink": [hue: 90.78, saturation: 67.84, level: 100],
    "Raspberry": [hue: 94, saturation: 100, level: 100]
];

// #endregion
