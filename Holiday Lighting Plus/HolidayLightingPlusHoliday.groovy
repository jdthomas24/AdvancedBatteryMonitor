/*
    Holiday Lighting Plus - Holiday  v1.0.4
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
    page(name: "datePage")
    page(name: "colorsPage")
}

// #region Pages

Map mainPage() {
    migrateMode();
    def valid = holidayIsValid();
    dynamicPage(name: "mainPage", title: displayName() ?: "New holiday", install: true, uninstall: true) {
        section() {
            paragraph rawHtml: true, pageCss() + statusHtml(valid)
        }
        section(sectionClass: "app-ui-links") {
            href name: "dateHref", page: "datePage", width: 6,
                title: "<i class='pi pi-calendar mr-2' aria-hidden='true'></i>Date",
                description: valid ? dateLine() : "Pick a holiday or set a date"
            href name: "colorsHref", page: "colorsPage", width: 6,
                title: "<i class='pi pi-palette mr-2' aria-hidden='true'></i>Colors",
                description: colorsLine()
            if( colorMaps() ) paragraph rawHtml: true, swatchesHtml()
        }
        section() {
            input "testHoliday", "button", width: 4, title: "<i class='pi pi-play mr-2' aria-hidden='true'></i>Test for 60 seconds",
                inputClass: "app-ui-button app-ui-button-primary"
            if( state.testNote ) {
                paragraph rawHtml: true, state.testNote
                state.remove("testNote");
            }
        }
    }
}

Map datePage() {
    migrateMode();
    dynamicPage(name: "datePage", title: "Date", nextPage: "mainPage") {
        section() {
            paragraph rawHtml: true, pageCss() + (holidayIsValid() ? datesSummaryHtml() : "")
            input "holidayMode", "enum", title: "This holiday is", width: 6, submitOnChange: true, defaultValue: MODE_PRESET,
                options: [(MODE_PRESET): "A built-in holiday (date worked out every year)", (MODE_CUSTOM): "My own date"]
        }
        if( mode() == MODE_PRESET ) {
            section(title: "<b>Holiday</b>") {
                input "holidayPresetKey", "enum", title: "Holiday", options: presetOptions(), submitOnChange: true, width: 6
                input "holidayName", "text", title: "Name (optional)", submitOnChange: true, width: 6,
                    description: PRESETS[holidayPresetKey]?.name ?: ""
            }
        }
        else {
            section(title: "<b>Holiday</b>") {
                input "holidayName", "text", title: "Name", required: true, submitOnChange: true, width: 6
                input "holidaySpan", "bool", title: "Runs more than one day", defaultValue: false, submitOnChange: true, width: 6
            }
            (holidaySpan ? ["Start", "End"] : ["End"]).each { date ->
                section(title: "<b>${holidaySpan ? "${date}s on" : "Falls on"}</b>") {
                    dateInputs(date);
                }
            }
        }
        if( !isSpan() ) {
            section(title: "<b>Options</b>") {
                input "holidayDayBefore", "bool", title: "Also show the evening before (like Christmas Eve)",
                    defaultValue: false, submitOnChange: true
            }
        }
    }
}

Map colorsPage() {
    state.colorIndices = state.colorIndices ?: [];
    dynamicPage(name: "colorsPage", title: "Colors", nextPage: "mainPage") {
        section(title: "<b>Pattern</b>") {
            paragraph rawHtml: true, pageCss()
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
        }
    }
}

private dateInputs(String date) {
    def formatter = DateTimeFormatter.ofPattern("MMMM");
    def monthOptions = Month.values().collectEntries { [it.toString(), LocalDate.now().with(it).format(formatter)] }
    formatter = DateTimeFormatter.ofPattern("EEEE");
    def dayOptions = DayOfWeek.values().collectEntries { [it.toString(), LocalDate.now().with(it).format(formatter)] }
    def key = "holiday${date}";

    input "${key}Type", "enum", title: "How the date is set", required: true, submitOnChange: true, width: 6, options: [
        (FIXED): "Same date every year (Dec 25)",
        (ORDINAL): "A weekday of a month (4th Thursday of November)",
        (SPECIAL): "Based on Easter, Passover or Rosh Hashanah"
    ]
    def type = settings["${key}Type"];
    if( type == FIXED ) {
        input "${key}Month", "enum", title: "Month", options: monthOptions, width: 3, required: true, submitOnChange: true
        def m = unarray(settings["${key}Month"]);
        input "${key}Day", "number", title: "Day", range: "1..${m ? Month.valueOf(m).length(true) : 31}", width: 3, required: true, submitOnChange: true
    }
    else if( type == ORDINAL ) {
        input "${key}Ordinal", "enum", title: "Which", options: ORDINALS, width: 2, required: true, submitOnChange: true
        input "${key}Weekday", "enum", title: "Day", options: dayOptions, width: 2, required: true, submitOnChange: true
        input "${key}Month", "enum", title: "Month", options: monthOptions, width: 2, required: true, submitOnChange: true
    }
    else if( type == SPECIAL ) {
        input "${key}Special", "enum", title: "Based on", options: SPECIALS, width: 6, required: true, submitOnChange: true
    }
    if( type ) {
        input "${key}Offset", "number", title: "Days before (-) or after (+)", range: "-60..60", width: 6, submitOnChange: true,
            defaultValue: 0
    }
}

// #endregion

// #region Page text

private String statusHtml(Boolean valid) {
    if( !valid ) return messageHtml("warn", "fa-solid fa-exclamation-triangle", "Open <b>Date</b> to pick a holiday or set a date.");
    if( !colorMaps() ) return messageHtml("warn", "fa-solid fa-exclamation-triangle", "Open <b>Colors</b> to add at least one color.");
    return datesSummaryHtml();
}

private String datesSummaryHtml() {
    def iso = holidayDatesIso();
    def fmt = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy");
    def when = iso ? (iso[0] == iso[1] ? LocalDate.parse(iso[0]).format(fmt) :
        "${LocalDate.parse(iso[0]).format(fmt)} to ${LocalDate.parse(iso[1]).format(fmt)}") : "";
    return messageHtml("success", "pi pi-calendar", "<b>${describeDates()}</b>" +
        (when ? "<div class='mt-1' style='font-size:14px;'>Next: ${when}</div>" : ""));
}

private String dateLine() {
    def iso = holidayDatesIso();
    def next = iso ? LocalDate.parse(iso[1]).format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy")) : "";
    return describeDates() + (next ? " · next ${next}" : "");
}

private String colorsLine() {
    def n = colorMaps().size();
    if( !n ) return "Add colors";
    def names = [(STATIC): "Static", (RANDOM): "Random", (SEQUENTIAL): "Sequential"];
    return "${n} color${n == 1 ? "" : "s"} · ${names[displaySettings().rotation] ?: "Static"}";
}

private String swatchesHtml() {
    "<div class='flex gap-2 flex-wrap mx-2'>" + colorMaps().collect {
        "<span style='display:inline-block;width:28px;height:28px;border-radius:4px;border:1px solid var(--surface-border, rgba(0,0,0,.12));background:${HSVtoRGB(it)};'></span>"
    }.join("") + "</div>"
}

private String hintHtml(String text) {
    "<div class='text-color-secondary' style='font-size:14px;line-height:1.45;'>${text}</div>"
}

private String messageHtml(String tone, String icon, String text) {
    "<div class='p-message p-message-${tone} hlp-message flex align-items-center gap-2 border-round'>" +
        "<div class='flex-shrink-0'><i class='${icon} text-xl' aria-hidden='true'></i></div>" +
        "<div class='min-w-0 flex-1'>${text}</div></div>"
}

// #endregion

void installed() { initialize() }

void updated() { initialize() }

void uninstalled() { parent?.holidayChanged() }

void initialize() {
    state.colorIndices = state.colorIndices ?: [];
    migrateMode();
    def name = displayName();
    if( name && app.label != name ) app.updateLabel(name);
    parent?.holidayChanged();
}

// Holidays made before v1.0.4 used the custom fields; ones that came from a list go back to built-in.
private void migrateMode() {
    if( settings["holidayMode"] ) return;
    def key = state.importId instanceof String && PRESETS[state.importId] ? state.importId : null;
    if( key ) {
        app.updateSetting("holidayMode", [type: "enum", value: MODE_PRESET]);
        app.updateSetting("holidayPresetKey", [type: "enum", value: key]);
    }
    else if( settings["holidayEndType"] ) {
        app.updateSetting("holidayMode", [type: "enum", value: MODE_CUSTOM]);
    }
}

private String mode() {
    settings["holidayMode"] ?: (settings["holidayEndType"] && !settings["holidayPresetKey"] ? MODE_CUSTOM : MODE_PRESET)
}

private Boolean isSpan() {
    mode() == MODE_PRESET ? PRESETS[holidayPresetKey]?.start != null : holidaySpan == true
}

private String displayName() {
    holidayName ?: (mode() == MODE_PRESET ? PRESETS[holidayPresetKey]?.name : null)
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
    return displayName() && specValid(dateSpec("End")) && (!isSpan() || specValid(dateSpec("Start")));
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
    def text = isSpan() ? "${specText(dateSpec("Start"))} to ${specText(dateSpec("End"))}" : specText(dateSpec("End"));
    if( !isSpan() && holidayDayBefore == true ) text += ", plus the evening before";
    return text;
}

def importId() { state.importId }

// Called by the parent's "Add holidays from a list". Runs outside a page, so settings save directly.
void importPreset(String key) {
    def p = PRESETS[key];
    if( !p ) return;
    app.updateSetting("holidayMode", [type: "enum", value: MODE_PRESET]);
    app.updateSetting("holidayPresetKey", [type: "enum", value: key]);
    app.updateSetting("holidayDayBefore", [type: "bool", value: false]);
    app.updateSetting("holidayRotation", [type: "enum", value: p.pattern]);
    app.updateSetting("holidayAlignment", [type: "bool", value: true]);
    app.updateSetting("holidayStagger", [type: "bool", value: p.pattern == RANDOM]);
    state.colorIndices = [];
    state.nextColorIndex = 0;
    p.colors.each { name -> addColor(COLORS[name]) };
    state.importId = key;
    app.updateLabel(p.name);
}

// #endregion

// #region Dates

// One date rule as a map (t, m, d, o, w, s, off), from the built-in holiday or the custom fields.
private Map dateSpec(String which) {
    if( mode() == MODE_PRESET ) {
        def p = PRESETS[holidayPresetKey];
        return p ? (which == "Start" ? p.start : p.end) : null;
    }
    def key = "holiday${which}";
    def t = settings["${key}Type"];
    if( !t ) return null;
    return [t: t, m: unarray(settings["${key}Month"]), d: settings["${key}Day"], o: unarray(settings["${key}Ordinal"])?.toString(),
        w: unarray(settings["${key}Weekday"]), s: unarray(settings["${key}Special"]), off: (settings["${key}Offset"] ?: 0) as Integer];
}

private Boolean specValid(Map spec) {
    if( !spec || !(spec.t in [ORDINAL, FIXED, SPECIAL]) ) return false;
    if( spec.t == SPECIAL ) return spec.s in SPECIALS.keySet();
    if( !spec.m ) return false;
    if( spec.t == ORDINAL ) return spec.o && spec.w;
    return spec.d != null;
}

private LocalDate holidayDate(String which, int year) {
    if( which == "Start" && !isSpan() ) {
        def end = holidayDate("End", year);
        return holidayDayBefore == true ? end?.minusDays(1) : end;
    }
    def spec = dateSpec(which);
    if( !specValid(spec) ) return null;
    LocalDate result;
    switch( spec.t ) {
        case FIXED:
            result = LocalDate.of(year, Month.valueOf(spec.m), spec.d as Integer);
            break;
        case ORDINAL:
            result = LocalDate.of(year, Month.valueOf(spec.m), 15)
                .with(dayOfWeekInMonth(Integer.parseInt(spec.o), DayOfWeek.valueOf(spec.w)));
            break;
        case SPECIAL:
            switch( spec.s ) {
                case "easter": result = easterForYear(year); break;
                case "passover": result = passoverForYear(year); break;
                case "roshHashanah": result = roshHashanahForYear(year); break;
            }
            break;
    }
    return result?.plusDays((spec.off ?: 0) as Integer);
}

// Picker options in calendar order, with how each date is worked out.
private List presetOptions() {
    PRESETS.collect { k, p ->
        def when = (p.start ? "${specText(p.start)} to ${specText(p.end)}" : specText(p.end));
        [(k): "${p.name} (${when == p.name ? "changes every year" : when})"]
    }
}

private String specText(Map spec) {
    if( !specValid(spec) ) return "date not set";
    def pre = "";
    def off = (spec.off ?: 0) as Integer;
    if( off ) pre = "${Math.abs(off)} day${Math.abs(off) > 1 ? "s" : ""} ${off > 0 ? "after" : "before"} ";
    if( spec.t == SPECIAL ) return pre + SPECIALS[spec.s];
    def month = Month.valueOf(spec.m).getDisplayName(java.time.format.TextStyle.FULL, Locale.US);
    if( spec.t == ORDINAL ) {
        def day = DayOfWeek.valueOf(spec.w).getDisplayName(java.time.format.TextStyle.FULL, Locale.US);
        return pre + "${ORDINALS[spec.o]} ${day} of ${month}";
    }
    return pre + "${month} ${spec.d}";
}

private unarray(thing) {
    return thing instanceof List ? thing[0] : thing;
}

// #endregion

@Field static final String MODE_PRESET = "preset";
@Field static final String MODE_CUSTOM = "custom";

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
