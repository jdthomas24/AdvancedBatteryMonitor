/*
    Holiday Lighting Plus - Holiday  v1.0.1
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
    def name = holidayName ?: "New Holiday";
    dynamicPage(name: "mainPage", title: name, install: true, uninstall: true) {
        section() {
            input "holidayName", "text", title: "Holiday name", required: true, submitOnChange: true
            if( holidayName && app.label != holidayName ) app.updateLabel(holidayName);
            input "holidaySpan", "bool", title: "Date range (more than one day)", defaultValue: false, submitOnChange: true
            if( !holidaySpan ) {
                input "holidayDayBefore", "bool", title: "Also show the day before (for evening displays)",
                    defaultValue: true, submitOnChange: true
            }
        }

        def dates = holidaySpan ? ["Start", "End"] : ["End"];
        dates.each { date ->
            section(holidaySpan ? "${date} date" : "Date") {
                dateInputs(date);
            }
        }
        if( holidayIsValid() ) {
            section() { paragraph "<b>${describeDates()}</b>" }
        }

        section("Colors") {
            displayOptions("holiday");
            paragraph PICKER_JS, width: 1
        }
        state.colorIndices.eachWithIndex { color, index ->
            drawColorSection("holiday", color, index);
        }
        section() {
            input "addColor", "button", title: "Add Color", width: 4
            input "testHoliday", "button", title: "Test (60 seconds)", width: 4
            if( state.testNote ) {
                paragraph state.testNote;
                state.remove("testNote");
            }
        }
    }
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
        state.testNote = colorMaps() ? "Testing on the lights for 60 seconds." : "Add a color first.";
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
    if( !holidaySpan && holidayDayBefore != false ) text += " (and the day before)";
    return text;
}

Integer importId() { state.importId }

// Fills this holiday from one of the parent's built-in lists.
void importHoliday(Map source) {
    app.updateSetting("holidayName", source.name);
    app.updateLabel(source.name);
    app.updateSetting("holidaySpan", source.startDate != null);
    app.updateSetting("holidayDayBefore", true);
    ["Start", "End"].each { d ->
        def src = source[d.toLowerCase() + "Date"];
        if( !src ) return;
        def key = "holiday${d}";
        app.updateSetting("${key}Type", src.type);
        if( src.type == SPECIAL ) {
            app.updateSetting("${key}Special", src.special);
        }
        else {
            app.updateSetting("${key}Month", src.month.toString());
            if( src.type == ORDINAL ) {
                app.updateSetting("${key}Ordinal", src.ordinal.toString());
                app.updateSetting("${key}Weekday", src.weekday.toString());
            }
            else {
                app.updateSetting("${key}Day", src.day);
            }
        }
        app.updateSetting("${key}Offset", src.offset ?: 0);
    }
    def cs = source.settings;
    app.updateSetting("holidayAlignment", cs.type != STATIC || cs.colors?.size() > 1);
    app.updateSetting("holidayRotation", cs.type);
    if( cs.type == RANDOM ) app.updateSetting("holidayStagger", true);
    state.colorIndices = [];
    state.nextColorIndex = 0;
    cs.colors.each { addColor(it) };
    state.importId = source.id;
}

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
        return holidayDayBefore == false ? end : end?.minusDays(1);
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
@Field static final String TRASH = "&#128465;"

void debug(String msg) { if( parent?.debugEnabled() ) log.debug "${app.label}: ${msg}" }
void warn(String msg) { log.warn "${app.label}: ${msg}" }

// #region Shared color tools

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

private String maybeBold(String text, Boolean bold) {
    if (bold) {
        return "<b>${text}</b>"
    } else {
        return text
    }
}

private drawPicker(inputKey) {
    def inputId = "settings[${inputKey}]";
    def colorOptions = COLORS.
        collect{ "<option value=\"${it.value}\">${it.key}</option>" }.
        join("\n");

    // First, the actual ColorMap input for a literal selection
    // Everything else transfers its value here.
    input inputKey, "COLOR_MAP", title: "", required: true, defaultValue: COLORS["White"]

    // Next, inject a color picker (and its scripts) to help with setting
    // the map:
    def pickerId = "colorPicker-${inputKey}"
    paragraph "<input type=\"color\" id=\"${pickerId}\" style=\"width: 95%;\" onChange=\"" +
        "let mapElement = document.getElementById('${inputId}');" +
        "mapElement.value = '';" +
        "hlSyncColors('${pickerId}', '${inputId}');" +
        "\">" +
        "<script type=\"text/javascript\">" +
        "hlOnReady(function() {" +
        "hlSyncColors(\"${pickerId}\", \"${inputId}\");" +
        "document.getElementById(\"${inputId}\").addEventListener(\"change\", function () {" +
        "        hlSyncColors(\"${pickerId}\", \"${inputId}\");" +
        "    });" +
        "})" +
        "</script>", width: 5

    // Then the preset options
    paragraph "<select onChange=\"" +
                "let mapElement = document.getElementById('${inputId}');" +
        "mapElement.value = this.value;" +
        "hlSyncColors('${pickerId}', '${inputId}');\">" +
        "${colorOptions}" +
        "</select>",width: 4
}

private drawColorSection(prefix, color, index) {
    def inputKey = "${prefix}Color${color}"
    debug("Color ${index+1} is ${settings[inputKey]}")

    // For each existing color slot, display four things:
    section("Color ${index+1}") {

        // Map, picker, and presets displayed here
        drawPicker(inputKey);

        // And finally a delete button.
        def delete = TRASH
        def capPrefix = prefix ? prefix[0].toUpperCase() + prefix[1..-1] : "";
        input "delete${capPrefix}Color${color}", "button", title: "${delete} Delete", submitOnChange: true, width: 3
    }
}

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

@Field static final Map COLORS = [
    "Choose a Preset": "",
    "White": [hue: 0, saturation: 0, level: 100],
    "Magenta": [hue: 82, saturation: 100, level: 100],
    "Pink": [hue: 90.78, saturation: 67.84, level: 100],
    "Raspberry": [hue: 94, saturation: 100, level: 100],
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
    "Purple": [hue: 77, saturation: 100, level: 100]
];

@Field static final String PICKER_JS = '''<script type="text/javascript">
function hlOnReady(fn) {
    if (window.jQuery) { jQuery(fn); }
    else if (document.readyState === "loading") { document.addEventListener("DOMContentLoaded", fn); }
    else { fn(); }
}
function hlSyncColors(pickerId, inputId) {
    var colorMap = document.getElementById(inputId);
    var picker = document.getElementById(pickerId);
    if (!colorMap || !picker) return;
    var colorStr = colorMap.value;
    if (colorStr) {
        try {
            var c = JSON.parse("{" + colorStr.replace(/(\\w+):/g, '"$1":').slice(1, -1) + "}");
            if (!isNaN(c.hue) && !isNaN(c.saturation) && !isNaN(c.level)) {
                var rgb = hlHSVtoRGB(c.hue / 100, c.saturation / 100, c.level / 100);
                picker.value = "#" + ((1 << 24) + (rgb.r << 16) + (rgb.g << 8) + rgb.b).toString(16).slice(1);
                return;
            }
        } catch (e) { }
    }
    var hex = picker.value;
    var hsv = hlRGBtoHSV(parseInt(hex.substring(1, 3), 16), parseInt(hex.substring(3, 5), 16), parseInt(hex.substring(5, 7), 16));
    colorMap.value = "[hue:" + hsv.h * 100 + ", saturation:" + hsv.s * 100 + ", level:" + hsv.v * 100 + "]";
}
function hlHSVtoRGB(h, s, v) {
    var r, g, b, i = Math.floor(h * 6), f = h * 6 - i, p = v * (1 - s), q = v * (1 - f * s), t = v * (1 - (1 - f) * s);
    switch (i % 6) {
        case 0: r = v; g = t; b = p; break;
        case 1: r = q; g = v; b = p; break;
        case 2: r = p; g = v; b = t; break;
        case 3: r = p; g = q; b = v; break;
        case 4: r = t; g = p; b = v; break;
        default: r = v; g = p; b = q;
    }
    return { r: Math.round(r * 255), g: Math.round(g * 255), b: Math.round(b * 255) };
}
function hlRGBtoHSV(r, g, b) {
    var max = Math.max(r, g, b), min = Math.min(r, g, b), d = max - min, h;
    var s = max === 0 ? 0 : d / max, v = max / 255;
    switch (max) {
        case min: h = 0; break;
        case r: h = ((g - b) + d * (g < b ? 6 : 0)) / (6 * d); break;
        case g: h = ((b - r) + d * 2) / (6 * d); break;
        default: h = ((r - g) + d * 4) / (6 * d);
    }
    return { h: h, s: s, v: v };
}
</script>'''

// #endregion

