/*
    Holiday Lighting Plus  v1.0.1
    Based on Holiday Lighting by Mike Bishop (https://github.com/MikeBishop/hubitat-holiday)
    Copyright (c) 2022 Mike Bishop. MIT License, see LICENSE in this folder.
    Changes copyright (c) 2026 jdthomas24, same license.

    Changes from the original:
    - Self-contained: color-tools library and color picker script are built in
    - Pick all RGB lights in one list
    - Optional restore of each light's prior state when the app releases it
    - Optional holiday switch (existing or created) that must be on for holiday lights to show
    - Each holiday is its own child app (Holiday Lighting Plus - Holiday)
*/
import groovy.transform.Field
import java.util.GregorianCalendar;
import java.time.*;
import java.time.format.DateTimeFormatter;
import static java.time.temporal.TemporalAdjusters.*;
import java.text.*;

definition (
    name: "Holiday Lighting Plus", namespace: "jdthomas24", author: "jdthomas24 (based on Holiday Lighting by Mike Bishop)",
    description: "Themed light shows on RGB lights on holidays, with light restore and an optional holiday switch",
    importUrl: "https://raw.githubusercontent.com/jdthomas24/Hubitat-Apps-Drivers/main/Holiday%20Lighting%20Plus/HolidayLightingPlus.groovy",
    category: "Lighting",
    iconUrl: "",
    iconX2Url: ""
)

preferences {
    page(name: "mainPage")
    page(name: "deviceSelection")
    page(name: "holidayDefinitions")
    page(name: "pageImport")
    page(name: "illuminationConfig")
    page(name: "advancedOptions")
}

Map mainPage() {
    dynamicPage(name: "mainPage", title: "Holiday Lighting Plus", install: true, uninstall: true) {
        initialize();
        section() {
            input "thisName", "text", title: "Name", submitOnChange: true
            if( thisName ) app.updateLabel("$thisName")
            def lightCount = lightDevices().size();
            href(name: "deviceSelectionHref", page: "deviceSelection", title: "Lights",
                description: lightCount ? "${lightCount} light${lightCount == 1 ? "" : "s"}" : "Pick your RGB lights")
        }
        section("Holidays") {
            if( app.getInstallationState() != "COMPLETE" ) {
                paragraph "Tap <b>Done</b> once to save, then come back to add holidays."
            }
            else {
                app(name: "holidayApps", appName: "Holiday Lighting Plus - Holiday", namespace: "jdthomas24",
                    title: "Add a holiday", multiple: true)
                def next = holidayList()[0];
                if( next ) paragraph "${next.active ? "Showing now" : "Next up"}: <b>${next.name}</b> (${next.start} to ${next.end})"
            }
            href(name: "holidaySelectionHref", page: "holidayDefinitions", title: "Holiday schedule and options",
                description: holidayScheduleSummary())
        }
        section("Everyday lighting") {
            href(name: "illuminationConfigHref", page: "illuminationConfig", title: "Non-holiday lighting",
                description: "Optional white or color lighting outside holidays")
        }
        section("Advanced") {
            href(name: "advancedHref", page: "advancedOptions", title: "Advanced options",
                description: "Restore lights, holiday switch, pause and hub variables")
            input "debugSpew", "bool", title: "Debug logging", submitOnChange: true, defaultValue: false
        }
    }
}

Map deviceSelection() {
    debug("Rendering deviceSelection");
    dynamicPage(name: "deviceSelection", title: "Devices to Use") {
        section("Devices for Holiday Display") {
            input "holidayLights", "capability.colorControl", title: "RGB lights",
                multiple: true, submitOnChange: true
            syncLightSlots();
        }
        debug("Finished with deviceSelection");
    }
}

Map advancedOptions() {
    debug("Rendering advancedOptions");
    dynamicPage(name: "advancedOptions", title: "Advanced Options") {
        def booleanVars = getGlobalVarsByType("boolean").collect{ it.key }
        def stringVars = getGlobalVarsByType("string").collect{ it.key }

        section("Suspend Holiday Lighting") {
            input "suspendSwitch", "capability.switch",
                title: "Switch to pause all instructions to lights"
            if( suspendSwitchOrientation == null ) {
                suspendSwitchOrientation = true;
            }
            input "suspendSwitchOrientation", "bool",
                title: "Pause when switch is " +
                    maybeBold("on", suspendSwitchOrientation == true) + " or " +
                    maybeBold("off", suspendSwitchOrientation == false),
                defaultValue: true, submitOnChange: true
            if( booleanVars.any() ) {
                if( suspendVarOrientation == null ) {
                    suspendVarOrientation = true;
                }
                input "suspendVar", "enum", options: booleanVars.sort(),
                    title: "Variable to pause all instructions to lights when true"
                input "suspendVarOrientation", "bool",
                    title: "Pause when variable is " +
                        maybeBold("true", suspendVarOrientation == true) + " or " +
                        maybeBold("false", suspendVarOrientation == false),
                    defaultValue: true, submitOnChange: true
            }
        }
        section("Restore Lights Afterward") {
            input "restoreLights", "bool",
                title: "When holiday or illumination lighting ends, put the lights back the way they were",
                defaultValue: false, submitOnChange: true
            if( restoreLights ) {
                paragraph "Each light's on/off, level and color are saved before the app changes it and put back afterward. " +
                    "With this off, the lights just turn off."
            }
        }
        section("Holiday Switch") {
            paragraph "Optional. Holiday lights only show while this switch is on <b>and</b> it's inside the holiday schedule."
            input "holidayGateType", "enum", title: "Holiday switch",
                options: [(GATE_NONE): "None (show whenever the schedule allows)",
                          (GATE_EXISTING): "Use a switch I pick",
                          (GATE_VIRTUAL): "Create a switch for rules"],
                defaultValue: GATE_NONE, submitOnChange: true
            if( holidayGateType == GATE_EXISTING ) {
                input "holidayGateSwitch", "capability.switch", title: "Switch", submitOnChange: true
            }
            else if( holidayGateType == GATE_VIRTUAL ) {
                def gate = getChildDevice(gateDni());
                paragraph gate ? "Switch: <b>${gate.displayName}</b>. Use it in Rule Machine or any app." :
                    "The switch is created when you tap Done."
            }
        }
        section("Notify other apps of Holiday Lighting actions") {
            if( stringVars.any() ) {
                input "holidayNameVar", "enum", options: stringVars.sort(),
                    title: "Variable to indicate current holiday"
            }
            if( booleanVars.any() ) {
                input "holidayVar", "enum", options: booleanVars.sort(),
                    title: "Variable to indicate holiday lights are being shown"
                input "illuminationTriggeredVar", "enum", options: booleanVars.sort(),
                    title: "Variable to indicate illumination was triggered"
            }
        }
        debug("Finished with advancedOptions");
    }
}

Map holidayDefinitions() {
    dynamicPage(name: "holidayDefinitions", title: "Holiday schedule and options") {
        section("When holiday lights show") {
            paragraph "Applies to every holiday. If two holidays overlap, the shorter one wins."
            selectStartStopTimes("holiday", "Show holiday lights");
        }
        section("Options") {
            input "frequency", "enum", title: "Change colors every",
                options: FREQ_OPTIONS, defaultValue: DEFAULT_FREQ, width: 6
            input "switchesForHoliday", "capability.switch", multiple: true, width: 6,
                title: "Also turn on these switches"
        }
        if( app.getInstallationState() == "COMPLETE" ) {
            section("Add holidays from a list") {
                input "importSelected", "enum", title: "Lists", options: GetDefaultHolidays().keySet(),
                    multiple: true, submitOnChange: true, width: 6
                if( importSelected ) {
                    href(name: "importHref", page: "pageImport", title: "Add them", width: 6)
                }
            }
        }
    }
}

Map pageImport() {
    dynamicPage(name: "pageImport", title: "Importing holidays", nextPage: "holidayDefinitions") {
        def existing = getChildApps()*.importId().findAll{ it != null };
        importSelected.each { list ->
            section(list) {
                GetDefaultHolidays()[list].each { source ->
                    if( source.id in existing ) {
                        paragraph "${source.name}: already added"
                        return;
                    }
                    try {
                        def child = addChildApp("jdthomas24", "Holiday Lighting Plus - Holiday", source.name);
                        child.importHoliday(source);
                        existing << source.id;
                        paragraph "${source.name}: added"
                    }
                    catch( Exception ex ) {
                        error(ex);
                        paragraph "${source.name}: failed (${ex.message})"
                    }
                }
            }
        }
        app.removeSetting("importSelected");
        runIn(2, "beginStateMachine");
    }
}

Map illuminationConfig() {
    debug("Rendering illuminationConfig");
    dynamicPage(name: "illuminationConfig", title: "Illumination Configuration") {
        section() {
            paragraph "Everyday lighting during the schedule below, always on or only with activity. " +
                "Holiday colors win when schedules overlap, unless there's activity."

            paragraph PICKER_JS, width:1;
        }
        section("Control Switch") {
            input "illuminationSwitch", "capability.switch",
                title: "Switch to control/reflect illumination state",
                submitOnChange: true
        }
        section("Schedule") {
            selectStartStopTimes("illumination", "Illumination");
        }

        def anySensors = motionTriggers || contactTriggers || lockTriggers;
        def anyTriggers = anySensors || illuminationSwitch;
        section("Activity Sensors") {
            input "motionTriggers", "capability.motionSensor",
                title: "Motion sensors to trigger lights when active",
                multiple: true, submitOnChange: true
            input "contactTriggers", "capability.contactSensor",
                title: "Contact sensors to trigger lights when open",
                multiple: true, submitOnChange: true
            input "lockTriggers", "capability.lock",
                title: "Locks to trigger lights when unlocked",
                multiple: true, submitOnChange: true

            if( anySensors ) {
                input "duration", "number", title: "How many minutes to stay illuminated after sensor activity stops?"
            }
        }
        def untriggeredMode = settings["untriggeredIlluminationMode"];
        if( anyTriggers ) {
            section("Lights When " + (anySensors ? "Activity Detected" : "Switched On")) {
                getIlluminationConfig("triggered", false);
                input "otherIlluminationSwitches", "capability.switch",
                    title: "Other switches to turn on", multiple: true
            }
        }
        else if( untriggeredMode == null || untriggeredMode == OFF ) {
            app.updateSetting("untriggeredIlluminationMode",
                lightDevices()*.
                    hasCapability("ColorTemperature").any{ a -> a } ?
                    CT : RGB);
        }

        section("Lights " + (anyTriggers ? "When Idle" : "During Illumination Period")) {
            getIlluminationConfig("untriggered", anyTriggers);
        }
    }
}

private void getIlluminationConfig(String prefix, Boolean allowOff) {
    def devices = lightDevices();
    def areLightsCT = devices*.hasCapability("ColorTemperature");
    def anyCT = areLightsCT.any{ a -> a };
    def anyNonCT = areLightsCT.any{ a -> !a };
    def options = [];
    def mode;
    if( allowOff ) {
        options.add(OFF);
    }
    if( anyCT ) {
        options.add(CT);
    }
    options.add(RGB);

    if( options.size() == 1 ) {
        mode = options[0];
        app.updateSetting("${prefix}IlluminationMode", options[0]);
    }
    else if (options.size() == 2 ) {
        def proxyKey = "${prefix}IlluminationModeProxy";
        mode = settings[proxyKey] ? options[1] : options[0];
        app.updateSetting("${prefix}IlluminationMode", mode);
        input proxyKey, "bool", defaultValue: false, submitOnChange: true,
            title: maybeBold(options[0], mode == options[0]) +
                " or " +
                maybeBold(options[1], mode == options[1])
    }
    else {
        mode = settings["${prefix}IlluminationMode"];
        input "${prefix}IlluminationMode", "enum", title: "Illumination Mode",
            options: options, submitOnChange: true, defaultValue: options[0],
            required: true
    }

    if( mode == CT ) {
        input "${prefix}ColorTemperature", "number", title: "Color temperature", width: 6, required: true, defaultValue: "2700"
        input "${prefix}Level", "number", title: "Brightness", width: 6, range: "1..100", required: true, defaultValue: "100"
        if( anyNonCT ) {
            paragraph "Note: Some lights do not support color temperature, so they will be turned off."
        }
    }
    else if( mode == RGB ) {
        drawPicker("${prefix}IlluminationColor");
    }

}

private selectStartStopTimes(prefix, description) {
    input "${prefix}StartTime", "enum", title: "${description} from...",
        width: 6, options: TIME_OPTIONS, submitOnChange: true
    input "${prefix}StopTime", "enum", title: "${description} until...",
        width: 6, options: TIME_OPTIONS, submitOnChange: true
    ["Start", "Stop"].each {
        if( settings["${prefix}${it}Time"] == CUSTOM ) {
            input "${prefix}${it}TimeCustom", "time", title: "${it} time", width: 6
        }
        else if (settings["${prefix}${it}Time"]) {
            input "${prefix}${it}TimeOffset", "number", title: "${it} offset (minutes, - for before)", width: 6, range: "-240..240"
        }
    }
    def useModesKey = "${prefix}UseModes";
    def useModes = settings[useModesKey] != null ? settings[useModesKey] : (settings["${prefix}Modes"] as Boolean);
    input useModesKey, "bool", title: "Also show during certain modes, any time of day",
        defaultValue: useModes, submitOnChange: true
    if( useModes ) {
        input "${prefix}Modes", "enum", title: "Modes", options: location.getModes()*.toString(), multiple: true
    }
    else if( settings["${prefix}Modes"] ) {
        app.removeSetting("${prefix}Modes");
    }
}

void updated() {
	initialize();
    syncLightSlots();
    ensureGateDevice();
    if( !restoreLights ) state.remove("savedLights");
    beginStateMachine();
}

void installed() {
	initialize();
}

void uninstalled() {
    getChildDevices()?.each { deleteChildDevice(it.deviceNetworkId) }
}

void initialize() {
    if( state.deviceIndices instanceof Boolean ) {
        state.deviceIndices = []
    }
    state.nextDeviceIndex = state.nextDeviceIndex ?: 0;
    state.deviceIndices = state.deviceIndices ?: [];
    migrateLightSlots();
    ["holidayIndices", "nextHolidayIndex", "colorIndices", "nextColorIndices", "imported", "editingHolidayIndex", "appType"].each{ state.remove(it) };

    updateSettings();
}

void updateSettings() {
    // Upgrade to triggered/untriggered illumination settings
    ["colorTemperature", "level", "illuminationColor"].each {
        if( settings[it] ) {
            app.updateSetting("triggered" + it[0].toUpperCase() + it[1..-1], settings[it]);
            app.removeSetting(it);
        }
    }

    // Migrate from sunriseTime/sunsetTime to midnight schedule
    unsubscribe(location, "sunriseTime");
    unsubscribe(location, "sunsetTime");
    unsubscribe(location, "systemStart");
    subscribe(location, "systemStart", "recoverSunriseSunset");
    startFixedSchedules();

    if( suspendSwitch != null && suspendSwitchOrientation == null ) {
        suspendSwitchOrientation = true;
    }
}

// #region Event Handlers

void beginStateMachine(event = null) {
    debug("Begin state machine");
    unsubscribe();
    unschedule();
    removeAllInUseGlobalVar();
    state.test = false;
    state.currentHoliday = null;
    state.sequentialIndex = null;

    subscribe(suspendSwitch, "switch", "determineNextLightMode");
    def gate = holidayGateDevice();
    if( gate ) subscribe(gate, "switch", "determineNextLightMode");
    if( suspendVar != null ) {
        subscribe(location, "variable:${suspendVar}", "determineNextLightMode");
        addInUseGlobalVar(suspendVar);
    }
    if( holidayVar != null ) {
        addInUseGlobalVar(holidayVar);
    }
    if( holidayActiveVar != null ) {
        addInUseGlobalVar(holidayActiveVar);
    }
    if( illuminationTriggeredVar != null ) {
        addInUseGlobalVar(illuminationTriggeredVar);
    }

    // Basic subscriptions -- subscribe to switch changes and schedule begin/end
    // of other periods.
    if( !illuminationSwitch || illuminationSwitch.currentValue("switch") == "off" ) {
        subscribe(illuminationSwitch, "switch.on", "beginIlluminationPeriod");
        state.lockIllumination = false;
    }
    else {
        subscribe(illuminationSwitch, "switch.off", "turnOffIllumination");
        // Leave lockIllumination however it already is.
    }

    if( duringIlluminationPeriod() ) {
        manageTriggerSubscriptions(true, false, "triggerIllumination");
        state.illuminationMode = anyIlluminationTriggers();
    }
    if( duringHolidayPeriod() ) {
        def possibleHoliday = getCurrentOrNextHoliday();
        state.currentHoliday = isDuringHoliday(possibleHoliday) ? possibleHoliday : null;
    }

    // Create schedules for things that don't change
    startFixedSchedules();

    // Listen for mode changes.
    if( illuminationModes || holidayModes ) {
        subscribe(location, "mode", "onModeChange");
    }

    // Listen for hub reboots.
    subscribe(location, "systemStart", "recoverSunriseSunset");

    // Figure out where we go from here.
    recoverSunriseSunset();
}

// Called by a holiday child's Test button.
void testHoliday(childId) {
    def child = holidayChild(childId);
    if( !child ) return;
    state.currentHoliday = child.id;
    state.test = true;
    captureLightStates();
    turnOffIllumination();
    beginHolidayPeriod();
    if( child.displaySettings().rotation != STATIC ) {
        [15, 30, 45].each { runIn(it, "conditionalLightUpdate", [overwrite: false]) };
    }
    runIn(60, "beginStateMachine");
}

// Called by a holiday child when it's saved or removed.
void holidayChanged() {
    runIn(2, "beginStateMachine");
}

Boolean debugEnabled() { debugSpew == true }

private onModeChange(evt) {
    debug("Mode changed to ${location.getMode().toString()}");
    if( duringHolidayPeriod() ) {
        beginHolidayPeriod();
    }
    else {
        endHolidayPeriod();
    }

    if( duringIlluminationPeriod() ) {
        beginIlluminationPeriod();
    }
    else {
        endIlluminationPeriod();
    }
}

void renameVariable(String oldName, String newName) {
    [
        "suspendVar",
        "holidayVar",
        "holidayNameVar",
        "illuminationTriggeredVar"
    ].each {
        if( settings[it] == oldName ) {
            app.updateSetting(it, newName);
            removeInUseGlobalVar(oldName);
            addInUseGlobalVar(newName);
        }
    }
}

private beginHolidayPeriod() {
    debug("Begin holiday period");
    state.currentHoliday = state.currentHoliday ?: getCurrentOrNextHoliday();
    if( state.currentHoliday == null ) {
        debug("No holiday is active");
        // This will call determineNextLightMode() for us.
        endHolidayPeriod();
    }
    else {
        // This will start the lights if the state is set, provided no triggers
        // pre-empt them.
        determineNextLightMode();
    }
}

private conditionalLightUpdate() {
    def child = holidayChild(state.currentHoliday);
    if( child && holidayGateOpen() ) {
        captureLightStates();
        debug("Do light update for ${child.label}");
        doLightUpdate(state.deviceIndices.collect{ "device${it}" }, child.colorMaps(), child.displaySettings());
    }
}

private endHolidayPeriod() {
    debug("Not in holiday period");
    state.currentHoliday = null;
    state.lastColors = null;
    unscheduleLightUpdate();
    determineNextLightMode();
}

private unscheduleLightUpdate() {
    unschedule("conditionalLightUpdate");
    unschedule("runHandler");
    unschedule("setColor");
}

private setBooleanVarsForState(holidayActive, illuminationTriggered) {
    setGlobalVar(holidayVar, holidayActive);
    setGlobalVar(illuminationTriggeredVar, illuminationTriggered);
}

private beginIlluminationPeriod(event = null) {
    if( illuminationSwitch?.getDeviceNetworkId() != null && event?.device?.getDeviceNetworkId() == illuminationSwitch?.getDeviceNetworkId() ) {
        if( !state.illuminationMode ) {
            state.lockIllumination = true;
        }
        else {
            debug("Ignoring duplicate switch trigger");
            return;
        }
    }

    debug("Begin illumination period" + (event ? " after ${event.device} sent ${event.value}" : ""));
    // Subscribe to the triggers
    manageTriggerSubscriptions(true, false, "triggerIllumination");

    state.illuminationMode = anyIlluminationTriggers();
    determineNextLightMode();
}

private anyIlluminationTriggers() {
    if( state.lockIllumination ) {
        debug "Illumination staying on due to control switch";
        return true;
    }

    def motion = motionTriggers.any { it.currentValue("motion") == "active" };
    def contact = contactTriggers.any { it.currentValue("contact") == "open" };
    def lock = lockTriggers.any { it.currentValue("lock").startsWith("unlocked") };

    debug "Motion: ${motion}, ${motionTriggers ? motionTriggers*.currentValue("motion") : "none"}";
    debug "Contact: ${contact}, ${contactTriggers ? contactTriggers*.currentValue("contact") : "none"}";
    debug "Lock: ${lock}, ${lockTriggers ? lockTriggers*.currentValue("lock") : "none"}";

    return motion || contact || lock;
}

private endIlluminationPeriod() {
    if( !duringIlluminationPeriod() ) {
        debug("End illumination period");
        turnOffIllumination();
    }
    else {
        debug("Not ending illumination period; still active");
    }
}

private triggerIllumination(event = null) {
    debug("Illumination triggered" + (event ? " after ${event.device} sent ${event.value}" : ""));
    if( appIsSuspended() ) {
        // Stop doing anything
        debug("Suspended; ignoring triggers until released.");
        return;
    }

    state.illuminationMode = true;
    state.lightsActive = true;
    setBooleanVarsForState(false, true);

    // Turn on the illumination switch, but stop listening to on
    unsubscribe(illuminationSwitch, "switch.on");
    illuminationSwitch?.on();
    subscribe(illuminationSwitch, "switch.off", "turnOffIllumination");

    applyIlluminationSettings("triggered");
    otherIlluminationSwitches*.on();

    manageTriggerSubscriptions(false, true, "checkIlluminationOff");
    unschedule("turnOffIllumination");
    unscheduleLightUpdate();
}

private Boolean appIsSuspended() {
    return suspendSwitch?.currentValue("switch") == (suspendSwitchOrientation ? "on" : "off") ||
        ( suspendVar && getGlobalVar(suspendVar)?.value == suspendVarOrientation );
}

private determineNextLightMode(event = null) {
    updateSettings();
    def holidayScheduled = state.currentHoliday != null && duringHolidayPeriod();
    def isHoliday = holidayScheduled && holidayGateOpen();
    if( holidayScheduled && !isHoliday ) {
        debug("Holiday switch is off; holiday display held");
        unscheduleLightUpdate();
    }
    def isIllumination = duringIlluminationPeriod();
    def isTriggered = state.illuminationMode ?: false;

    if( appIsSuspended() ) {
        // Stop doing anything
        debug("Suspended; ignoring triggers until released.");
        unscheduleLightUpdate();
        return;
    }

    debug("Determine next light mode: holiday=${isHoliday}, illumination=${isIllumination}, triggered=${isTriggered}");
    if( isIllumination && isTriggered ) {
        triggerIllumination();
        checkIlluminationOff();
    }
    else
    {
        if( illuminationSwitch?.currentValue("switch") == "on" ) {
            debug("Illumination switch is on; turning off");
            illuminationSwitch.off();
        }
        switchesOff(otherIlluminationSwitches);
        if ( isHoliday ) {
            if( state.test || isDuringHoliday(state.currentHoliday) ) {
                debug("Holiday is active");
                setBooleanVarsForState(true, false);

                // We're going to start the display; unless it's static,
                // schedule the updates.
                def handlerName = "conditionalLightUpdate";
                def child = holidayChild(state.currentHoliday);
                scheduleHandler(handlerName, holidayFrequency(),
                    child && child.displaySettings().rotation != STATIC &&
                        child.colorMaps().size() > 1 && !state.test
                );
                switchesForHoliday*.on();
                state.lightsActive = true;
            }
            else {
                debug("Holiday is not active");
                endHolidayPeriod();
            }
        }
        else if ( isIllumination ) {
            switchesOff(switchesForHoliday);
            setBooleanVarsForState(false, false);
            applyIlluminationSettings("untriggered");
        }
        else {
            setBooleanVarsForState(false, false);
            lightsOff();
        }
    }
}

private applyIlluminationSettings(String prefix) {
    def mode = settings["${prefix}IlluminationMode"];
    def devices = lightDevices();
    def ctDevices = devices?.findAll { it.hasCapability("ColorTemperature")} ?: [];
    debug("CT-capable devices: ${ctDevices.inspect()}");
    def rgbOnlyDevices = devices?.minus(ctDevices) ?: [];
    debug("RGB-only devices: ${rgbOnlyDevices.inspect()}");
    setGlobalVar(holidayVar, false);

    if( mode == null ) {
        if( prefix == "triggered" ) {
            mode = (
                    ( ctDevices.size() >= devices.size() / 2) &&
                    settings["triggeredColorTemperature"] != null) ?
                CT : RGB;
        }
        else {
            mode = OFF;
        }
    }
    debug("Illumination mode for ${prefix}: ${mode}");

    if( mode == CT || mode == RGB ) captureLightStates();

    switch( mode ) {
        case CT:
            def colorTemperature = settings["${prefix}ColorTemperature"];
            def level = settings["${prefix}Level"];
            if( colorTemperature == null ) {
                warn("No color temperature set for ${prefix} illumination; defaulting to 2700");
                colorTemperature = 2700;
            }
            if( level == null ) {
                warn("No level set for illumination; defaulting to 100");
                level = 100;
            }
            debug("Setting color temperature to ${colorTemperature}K and level to ${level}%");
            ctDevices*.setColorTemperature(colorTemperature, level);
            switchesOff(rgbOnlyDevices);
            state.lightsActive = true;
            break;
        case RGB:
            def colorMap = null;
            def illuminationColor = settings["${prefix}IlluminationColor"];
            if( illuminationColor != null ) {
                colorMap = colorMapFor(illuminationColor);
            }

            if( colorMap == null ) {
                warn("No color set for illumination; defaulting to white");
                colorMap = COLORS["White"];
            }
            debug("Setting color to ${colorMap.inspect()}");
            devices*.setColor(colorMap);
            state.lightsActive = true;
            break;
        case OFF:
            lightsOff();
            break;
        default:
            error("Unknown illumination mode: ${mode}");
            break;
    }
}

private checkIlluminationOff(event = null) {
    debug("Checking if illumination is still triggered" + (event ? " after ${event.device} sent ${event.value}" : ""));
    if( !anyIlluminationTriggers() ) {
            debug("No sensor activity detected, switching to untriggered in ${duration} minutes");
            manageTriggerSubscriptions(false, true);
            runIn((duration ?: 0) * 60, "turnOffIllumination");
    }
}

private turnOffIllumination(event = null) {
    if( illuminationSwitch && event?.device?.getDeviceNetworkId() == illuminationSwitch.getDeviceNetworkId() ) {
        if( state.illuminationMode ) {
            state.lockIllumination = false;
        }
        else {
            debug("Ignoring duplicate switch trigger");
            return;
        }
    }
    debug("Illumination not triggered" + (event ? " after ${event.device} sent ${event.value}" : ""));
    state.illuminationMode = false;

    unschedule("turnOffIllumination");
    unsubscribe(illuminationSwitch, "switch.off");
    subscribe(illuminationSwitch, "switch.on", "beginIlluminationPeriod");

    manageTriggerSubscriptions(!duringIlluminationPeriod(), true);
    determineNextLightMode();
}

private dateIsBetweenInclusive(date, start, end) {
    return start && end && (date?.isEqual(start) || date?.isAfter(start)) &&
        (date?.isBefore(end) || date?.isEqual(end));
}

private getHolidayDates(childId) {
    def iso = holidayChild(childId)?.holidayDatesIso();
    if( !iso ) return [];
    def startDate = LocalDate.parse(iso[0]);
    def endDate = LocalDate.parse(iso[1]);
    // Display window crossing midnight runs into the next day.
    if( getLocalTime("holidayStop")?.isBefore(getLocalTime("holidayStart")) ) {
        endDate = endDate.plusDays(1);
    }
    return [startDate, endDate];
}

private getCurrentOrNextHoliday() {
    def list = holidayList();
    def current = list.find{ it.active };
    if( current ) {
        debug("Selected holiday: ${current.name}");
        setGlobalVar(holidayNameVar, current.name);
        return current.id;
    }
    setGlobalVar(holidayNameVar, "");
    debug(list ? "Next holiday: ${list[0].name}" : "No holidays");
    return list ? list[0].id : null;
}

// Valid holidays, active first (shortest wins), then by start date.
private List holidayList() {
    def today = LocalDate.now();
    def fmt = DateTimeFormatter.ofPattern("MMM d");
    def list = (getChildApps() ?: []).findAll{ it.holidayIsValid() }.collect{ c ->
        def d = getHolidayDates(c.id);
        d ? [id: c.id, name: c.label, s: d[0], e: d[1], start: d[0].format(fmt), end: d[1].format(fmt),
             active: dateIsBetweenInclusive(today, d[0], d[1])] : null
    }.findAll{ it };
    return list.sort{ a, b ->
        (b.active <=> a.active) ?:
        (a.active ? Duration.between(a.s.atStartOfDay(), a.e.atStartOfDay()) <=> Duration.between(b.s.atStartOfDay(), b.e.atStartOfDay()) : 0) ?:
        (a.s <=> b.s) ?: (a.e <=> b.e)
    };
}

private holidayChild(id) {
    return id == null ? null : getChildApps()?.find{ it.id == id };
}

private String holidayScheduleSummary() {
    def t = { pre ->
        def v = settings["${pre}Time"];
        if( !v ) return null;
        if( v == CUSTOM ) {
            def d = settings["${pre}TimeCustom"] ? timeToday(settings["${pre}TimeCustom"]) : null;
            if( !d ) return "a set time";
            def f = new SimpleDateFormat("h:mm a");
            f.setTimeZone(location.timeZone);
            return f.format(d);
        }
        def off = (settings["${pre}TimeOffset"] ?: 0) as Integer;
        return TIME_OPTIONS[v] + (off ? " ${off > 0 ? "+" : ""}${off} min" : "");
    };
    def a = t("holidayStart"), b = t("holidayStop");
    def text = a && b ? "${a} to ${b}" : "Set the times holiday lights show";
    return text + ", colors change every ${FREQ_OPTIONS.find{ it.key.toString() == holidayFrequency() }?.value ?: "5 minutes"}";
}

private lightsOff() {
    unscheduleLightUpdate();
    if( state.lightsActive ) {
        if( !restoreLightStates() ) {
            debug("Turning off lights");
            switchesOff(lightDevices());
        }
        switchesOff(otherIlluminationSwitches);
        switchesOff(switchesForHoliday);
        state.lightsActive = false;
    }
    setGlobalVar(holidayVar, false);
}

private switchesOff(switches) {
    switches.findAll{ it.currentValue("switch") == "on" }*.off();
}

private manageTriggerSubscriptions(active, inactive, handler = null) {
    def triggerTypes =
        [["motion", "active", "inactive"],
         ["contact", "open", "closed"],
         ["lock", "unlocked", "locked"]];

    triggerTypes.each{
        def type = it[0];
        def activeEvent = "${type}.${it[1]}";
        def inactiveEvent = "${type}.${it[2]}";
        if( handler ) {
            if( active ) this.subscribe(settings["${type}Triggers"], activeEvent, handler);
            if( inactive ) this.subscribe(settings["${type}Triggers"], inactiveEvent, handler);
        }
        else {
            if( active ) this.unsubscribe(settings["${type}Triggers"], activeEvent);
            if( inactive ) this.unsubscribe(settings["${type}Triggers"], inactiveEvent);
        }
    }
}

private scheduleSunriseAndSunset(event = null) {
    def now = new Date();
    if( event ) {
        // Patch up legacy install
        updateSettings();
    }

    // Schedule for today's events
    def sunrise = location.sunrise;
    def sunset = location.sunset;

    debug("Got sunrise: ${sunrise} and sunset: ${sunset} from location data");

    // Sunrise/sunset just changed, so schedule the upcoming events...
    PREFIX_AND_HANDLERS.each {
        def prefix = it[0];
        def handler = it[1];
        def targetTime = settings["${prefix}Time"];
        if ( [SUNRISE, SUNSET].contains(targetTime) ) {
            def offset = settings["${prefix}TimeOffset"] ?: 0;
            def time = targetTime == SUNRISE ? sunrise : sunset;

            // Apply offset
            def scheduleFor = Date.from(time.toInstant().plus(Duration.ofMinutes(offset)));

            if( scheduleFor.after(now) ) {
                debug("Scheduling ${prefix} for ${scheduleFor} (${targetTime} with ${offset} minutes offset)");
                runOnce(scheduleFor, handler);
                return true;
            }
            else {
                debug("Not scheduling ${prefix} for ${scheduleFor}, which is in the past");
                return false;
            }
        }
    }
}

// This runs at midnight and at the end of beginStateMachine()
private void recoverSunriseSunset(event = null) {
    scheduleSunriseAndSunset();
    getCurrentOrNextHoliday();
    determineNextLightMode();
}

@Field static final List PREFIX_AND_HANDLERS = [
    ["illuminationStart", "beginIlluminationPeriod"],
    ["illuminationStop", "endIlluminationPeriod"],
    ["holidayStart", "beginHolidayPeriod"],
    ["holidayStop", "endHolidayPeriod"]
];

private startFixedSchedules() {
    schedule("15 0 0 * * ?", "recoverSunriseSunset");

    PREFIX_AND_HANDLERS.each {
        def prefix = it[0];
        def handler = it[1];
        if( settings["${prefix}Time"] == CUSTOM ) {
            def time = getAsTimeString(prefix);
            debug("Scheduling ${handler} for ${time} (custom)");
            schedule(time, handler);
        }
    }
}

// #endregion

// #region Time Helper Functions

private getMaxTimePeriod(prefix, startStop) {
    def modesActive = (settings["${prefix}Modes"]?.size() ?: 0) > 0;
    def time = getLocalTime("${prefix}${startStop}");
    if( time && !modesActive ) {
        return time;
    }
    else {
        return startStop == "Start" ? LocalTime.MIDNIGHT : LocalTime.MAX;
    }
}

private isDuringHoliday(currentHoliday) {
    def dates = getHolidayDates(currentHoliday);
    if( !dates ) return false;
    def startTime = LocalDateTime.of(dates[0],
            getMaxTimePeriod("holiday", "Start")
    );
    def endTime = LocalDateTime.of(dates[1],
            getMaxTimePeriod("holiday", "Stop")
    );
    def now = LocalDateTime.now();

    return now.isAfter(startTime) && now.isBefore(endTime);
}

private getAsTimeString(prefix) {
    def legacyDate = timeToday(settings["${prefix}TimeCustom"]);

    if( legacyDate ) {
        return "0 " + new SimpleDateFormat("m H").format(legacyDate) +
            " * * ?";
    }
    return null;
}

private Boolean duringHolidayPeriod() {
    return duringPeriod("holiday");
}

private Boolean duringIlluminationPeriod() {
    return duringPeriod("illumination") || state.lockIllumination;
}

private Boolean duringPeriod(prefix) {
    def beginTime = getLocalTimeToday("${prefix}Start");
    def endTime = getLocalTimeToday("${prefix}Stop");
    def activeModes = settings["${prefix}Modes"];

    if( activeModes?.contains(location.getMode().toString()) ) {
        return true;
    }

    if( !beginTime || !endTime ) {
        if( !activeModes ) {
            debug("No ${prefix} time set; ${beginTime} - ${endTime}");
        }
        return false;
    }

    def reverseResults = endTime < beginTime;
    if( reverseResults ) (beginTime, endTime) = [endTime, beginTime];

    def now = LocalDateTime.now();
    def result = now.isAfter(beginTime) && now.isBefore(endTime);
    return reverseResults ? !result : result;
}

private LocalDateTime getLocalTimeToday(prefix) {
    def localTime = getLocalTime(prefix);
    if( localTime ) {
        return LocalDateTime.of(LocalDate.now(), localTime);
    }
    else {
        return null;
    }
}

private LocalDateTime getNextLocalTime(prefix) {
    def today = getLocalTimeToday(prefix);
    if( today && LocalDateTime.now().isAfter(today) ) {
        return today.plusDays(1);
    }
    else {
        return today;
    }
}

private LocalTime getLocalTime(prefix) {
    def offset = settings["${prefix}TimeOffset"] ?: 0;
    def result;
    switch(settings["${prefix}Time"]) {
        case SUNRISE:
            result = location.sunrise;
            break;
        case SUNSET:
            result = location.sunset;
            break;
        case CUSTOM:
            result = timeToday(settings["${prefix}TimeCustom"]);
            break;
        default:
            return null;
    }
    if( result ) {
        return LocalTime.parse(new SimpleDateFormat("HH:mm:ss").format(result)).plusMinutes(offset);
    }
    else {
        return null;
    }
}

// #endregion

// #region Constants

// UI Elements
@Field static final Map ORDINALS = [
    "1": "First",
    "2": "Second",
    "3": "Third",
    "4": "Fourth",
    "5": "Fifth",
    "-1": "Last"
]

@Field static final Map TIME_OPTIONS = [
    sunrise: "Sunrise",
    sunset:  "Sunset",
    custom:  "A specific time..."
];

@Field static final Map SPECIALS = [
    "easter": "Easter",
    "passover": "Passover",
    "roshHashanah": "Rosh Hashanah",
    // Others to be added later
]
@Field static final String ORDINAL = "ordinal";
@Field static final String FIXED = "fixed";
@Field static final String SPECIAL = "special";

@Field static final String SUNRISE = "sunrise";
@Field static final String SUNSET = "sunset";
@Field static final String CUSTOM = "custom";

@Field static final String OFF = "Off";
@Field static final String CT = "Color Temperature";
@Field static final String RGB = "RGB Color";

// Can't be constants because they reference other fields, but effectively constants.
private Map GetHolidayByID(int id) {
    final Map RedWhiteAndBlue = [type: RANDOM, colors:[COLORS["Red"], COLORS["White"], COLORS["Blue"]]];
    final List MasterHolidayList = [
        // 0
        [name: "Presidents Day", endDate: [type: ORDINAL, month: Month.FEBRUARY, weekday: DayOfWeek.MONDAY, ordinal: 3], settings: RedWhiteAndBlue],
        // 1
        [name: "St. Patrick's Day", endDate: [type: FIXED, month: Month.MARCH, day: 17], settings: [ type: STATIC, colors: [COLORS["Green"]]]],
        // 2
        [name: "Memorial Day", endDate: [type: ORDINAL, month: Month.MAY, weekday: DayOfWeek.MONDAY, ordinal: -1], settings: RedWhiteAndBlue],
        // 3
        [name: "Pride Month", startDate: [type: FIXED, month: Month.JUNE, day: 1],
            endDate: [type: FIXED, month: Month.JUNE, day: 30],
            settings: [ type: SEQUENTIAL,
                colors: [COLORS["Red"], COLORS["Orange"], COLORS["Yellow"],
                        COLORS["Green"], COLORS["Blue"], COLORS["Purple"]]
            ]
        ],
        // 4
        [name: "Juneteenth", endDate: [type: FIXED, month: Month.JUNE, day: 19], settings: RedWhiteAndBlue],
        // 5
        [name: "Independence Day", endDate: [type: FIXED, month: Month.JULY, day: 4], settings: RedWhiteAndBlue],
        // 6
        [name: "Labor Day", endDate: [type: ORDINAL, month: Month.SEPTEMBER, weekday: DayOfWeek.MONDAY, ordinal: 1], settings: RedWhiteAndBlue],
        // 7
        [name: "Veterans Day", endDate: [type: FIXED, month: Month.OCTOBER, day: 11], settings: RedWhiteAndBlue],
        // 8
        [name: "Halloween", endDate: [type: FIXED, month: Month.OCTOBER, day: 31], settings: [ type: STATIC,
            colors: [COLORS["Orange"], COLORS["Indigo"]]]],
        // 9
        [name: "Thanksgiving Day", endDate: [type: ORDINAL, month: Month.NOVEMBER, weekday: DayOfWeek.THURSDAY, ordinal: 4],
            settings: [ type: STATIC, colors: [COLORS["Orange"], COLORS["White"]]]],
        // 10
        [name: "Christmas", startDate: [type: ORDINAL, month: Month.NOVEMBER, weekday: DayOfWeek.THURSDAY, ordinal: 4, offset: 1],
            endDate: [type: FIXED, month: Month.DECEMBER, day: 26],
            settings: [ type: RANDOM, colors: [COLORS["Red"], COLORS["Green"]]]],
        // 11
        [name: "Valentine's Day", endDate: [type: FIXED, month: Month.FEBRUARY, day: 14],
            settings: [ type: RANDOM, colors: [COLORS["Red"], COLORS["Pink"], COLORS["Raspberry"]]]],
        // 12
        [name: "Easter", endDate: [type: SPECIAL, special: "easter"], settings: [ type: STATIC, colors: [COLORS["White"], COLORS["Amber"]]]],
        // 13
        [name: "Holy Week", startDate: [type: SPECIAL, special: "easter", offset: -7],
            endDate: [type: SPECIAL, special: "easter", offset: -1],
            settings: [ type: STATIC, colors: [COLORS["Purple"]]]],
        // 14
        [name: "Pentecost", endDate: [type: SPECIAL, special: "easter", offset: 50], settings: [ type: STATIC, colors: [COLORS["Red"]]]],
        // 15
        [name: "Epiphany", endDate: [type: FIXED, month: Month.JANUARY, day: 6], settings: [ type: STATIC, colors: [COLORS["Green"]]]],
        // 16
        [name: "Passover", startDate: [type: SPECIAL, special: "passover", offset: -1],
            endDate: [type: SPECIAL, special: "passover", offset: 7],
            settings: [ type: STATIC, colors: [COLORS["Blue"], COLORS["Purple"]]]],
        // 17
        [name: "Rosh Hashanah", endDate: [type: SPECIAL, special: "roshHashanah"],
            settings: [ type: STATIC, colors: [COLORS["Red"], COLORS["White"]]]],
    ];
    return MasterHolidayList[id];
}

private Map GetDefaultHolidays() {
    final Map indices = [
        "United States": [
            0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11
        ],
        "Christian": [
            10, 12, 13, 14, 15
        ],
        "Jewish": [
            16, 17
        ]
    ];
    return indices.collectEntries{
        [it.key, it.value.collect{
            def holiday = GetHolidayByID(it);
            holiday["id"] = it;
            holiday
        }]
    }
}
// #endregion

// #region Light selection, restore and holiday switch

@Field static final String GATE_NONE = "none";
@Field static final String DEFAULT_FREQ = "5";

private String holidayFrequency() { (frequency ?: DEFAULT_FREQ).toString() }
@Field static final String GATE_EXISTING = "existing";
@Field static final String GATE_VIRTUAL = "virtual";

// The single multi-select list is the source of truth; the deviceN slots are kept
// in step because color-tools addresses lights by setting name.
private List lightDevices() {
    def sel = settings["holidayLights"];
    if( sel != null ) return (sel instanceof Collection ? sel : [sel]).findAll{ it };
    if( state.lightsListSet ) return [];   // list was used, then cleared
    return (state.deviceIndices ?: []).collect{ settings["device${it}"] }.findAll{ it };
}

// One time: move lights picked the old way (one per slot) into the new list.
private void migrateLightSlots() {
    if( state.lightsMigrated ) return;
    state.lightsMigrated = true;
    if( settings["holidayLights"] == null ) {
        def ids = (state.deviceIndices ?: []).collect{ settings["device${it}"]?.id?.toString() }.findAll{ it };
        if( ids ) app.updateSetting("holidayLights", [type: "capability.colorControl", value: ids]);
    }
}

private void syncLightSlots() {
    if( !state.lightsMigrated ) return;
    if( settings["holidayLights"] != null ) state.lightsListSet = true;
    def want = lightDevices().collect{ it.id.toString() };
    def have = (state.deviceIndices ?: []).collect{ settings["device${it}"]?.id?.toString() };
    if( want == have ) return;
    (state.deviceIndices ?: []).each{ app.removeSetting("device${it}") };
    def indices = [];
    want.eachWithIndex{ id, i ->
        app.updateSetting("device${i}", [type: "capability.colorControl", value: id]);
        indices << i;
    };
    state.deviceIndices = indices;
    state.nextDeviceIndex = indices.size();
    debug("Light slots synced: ${want}");
}

private void captureLightStates() {
    if( !restoreLights || state.savedLights ) return;
    def saved = [:];
    lightDevices().each{ d ->
        saved[d.id.toString()] = [
            sw: d.currentValue("switch"), lvl: d.currentValue("level"),
            mode: d.currentValue("colorMode"), hue: d.currentValue("hue"),
            sat: d.currentValue("saturation"), ct: d.currentValue("colorTemperature")
        ];
    };
    state.savedLights = saved;
    debug("Saved light states: ${saved}");
}

// Returns true if it restored, false if restore is off or nothing was saved.
private Boolean restoreLightStates() {
    def saved = state.savedLights;
    if( !restoreLights || !saved ) return false;
    unscheduleLightUpdate();
    lightDevices().each{ d ->
        def s = saved[d.id.toString()];
        if( !s || s.sw != "on" ) {
            d.off();
        }
        else if( s.mode == "CT" && s.ct != null && d.hasCapability("ColorTemperature") ) {
            d.setColorTemperature(s.ct as Integer, (s.lvl ?: 100) as Integer);
        }
        else if( s.hue != null && s.sat != null ) {
            d.setColor([hue: s.hue, saturation: s.sat, level: s.lvl ?: 100]);
        }
        else if( s.lvl != null && d.hasCapability("SwitchLevel") ) {
            d.setLevel(s.lvl as Integer);
        }
        else {
            d.on();
        }
    };
    state.remove("savedLights");
    debug("Restored light states");
    return true;
}

private String gateDni() { "holidayGate-${app.id}" }

private holidayGateDevice() {
    switch( holidayGateType ) {
        case GATE_EXISTING: return holidayGateSwitch;
        case GATE_VIRTUAL: return getChildDevice(gateDni());
        default: return null;
    }
}

// Tests always run; with no switch set the schedule alone decides.
private Boolean holidayGateOpen() {
    if( state.test ) return true;
    def gate = holidayGateDevice();
    return gate == null || gate.currentValue("switch") == "on";
}

private void ensureGateDevice() {
    if( holidayGateType != GATE_VIRTUAL || getChildDevice(gateDni()) ) return;
    try {
        addChildDevice("hubitat", "Virtual Switch", gateDni(),
            [name: "Holiday Lighting Switch", label: "${app.label ?: 'Holiday Lighting'} Switch", isComponent: false]);
    }
    catch( Exception ex ) {
        error("Couldn't create the holiday switch: ${ex}");
    }
}

// Accepts a color setting's value (Map or "[hue:.., saturation:.., level:..]" string).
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

// #endregion

// #region Shared color tools (from color-tools library)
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


private scheduleHandler(handlerName, frequency, recurring = true) {
    unschedule(handlerName);
    unschedule("runHandler");
    if( frequency && recurring ) {
        debug("Scheduling ${handlerName} every ${frequency} minutes");
        def dFreq = Double.parseDouble(frequency);
        state.spread = dFreq * 60;
        if (dFreq < 1 ) {
            runEvery1Minute("runHandler", [data: [
                handlerName: handlerName,
                interval: (int) (state.spread)
            ]]);
        }
        else {
            switch(Integer.parseInt(frequency)) {
                case 1:
                    runEvery1Minute(handlerName);
                    break;
                case 5:
                    runEvery5Minutes(handlerName);
                    break;
                case 10:
                    runEvery10Minutes(handlerName);
                    break;
                case 15:
                    runEvery15Minutes(handlerName);
                    break;
                case 30:
                    runEvery30Minutes(handlerName);
                    break;
                case 60:
                    runEvery1Hour(handlerName);
                    break;
                case 180:
                    runEvery3Hours(handlerName);
                    break;
                default:
                    log.error "Invalid frequency: ${frequency.inspect()}";
            }
        }
    }
    this."${handlerName}"()
}

private runHandler(data) {
    def handlerName = data.handlerName;
    def interval = data.interval;
    debug "Running ${handlerName} on interval ${interval}";
    def delays = 0.step(60, interval) {
        debug("Running ${handlerName} in ${it} seconds");
        runIn(it, handlerName, [overwrite: false]);
    };
}

private getColors(List colors, desiredLength, String mode) {
    if( desiredLength == 0 || !colors ) {
        if( !colors ) warn("No valid colors found!");
        return [];
    }
    def additional = mode == SEQUENTIAL ? colors.size() : 0;
    def result = [];
    while( result.size() < desiredLength + additional ) result += colors;
    if( mode == RANDOM ) Collections.shuffle(result);

    def offset = 0;
    if( mode == SEQUENTIAL ) {
        offset = state.sequentialIndex ?: 0;
        state.sequentialIndex = (offset + 1) % (additional ?: 1);
    }
    def subList = result[offset..<(offset + desiredLength)];
    def reshuffles = 0;
    while( colors.size() > 1 && mode == RANDOM && subList == state.lastColors && reshuffles < 10 ) {
        reshuffles++;
        Collections.shuffle(result);
        subList = result[offset..<(offset + desiredLength)];
    }
    debug("Colors this round: ${subList.inspect()}");
    state.lastColors = subList;
    return subList;
}

private doLightUpdate(List devices, List colorList, Map display) {
    devices = display.alignment ? devices.collect{ [it] } : [devices];
    def colors = getColors(colorList, devices.size(), display.rotation);
    if( !colors ) return;
    def multi = colorList.size() > 1;
    def delays = multi ? generateDelays(display.stagger, devices.size()) : (0..<devices.size()).collect{ 0 };
    [devices, colors, delays].transpose().collectMany{
        def inner = multi ? generateDelays(display.stagger, it[0].size()) : (0..<it[0].size()).collect{ 0 };
        [it[0], inner].transpose().collect{ dt -> [dt[0], it[1], dt[1] + it[2]] }
    }.groupBy{ it[2] }.each {
        def pairs = it.value.collect{ [device: it[0], color: it[1]] };
        runInMillis((Long) (it.key * 1000), "setColor", [data: [deviceColorPairs: pairs], overwrite: false]);
    }
}

private setColor(data) {
    data.deviceColorPairs.groupBy{it.color.inspect()}.each{
        def color = it.value[0].color;
        def devices = it.value.collect{ hydrateDevice(it.device) };
        debug("Setting ${devices} to ${color}");
        devices*.setColor(color);
    }
}

private generateDelays(Boolean stagger, count) {
    if( count == 1 || !stagger ) return (0..<count).collect{ 0 };
    def result = [];
    0.step(state.spread ?: 60, (state.spread ?: 60) / count) { result << it };
    Collections.shuffle(result);
    return result;
}

@Field static final Map FREQ_OPTIONS = [
    0.25: "15 seconds",
    0.5: "30 seconds",
    1: "1 minute",
    5: "5 minutes",
    10: "10 minutes",
    15: "15 minutes",
    30: "30 minutes",
    60: "1 hour",
    180: "3 hours"
];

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

// Standardized strings
@Field static final String STATIC = "static";
@Field static final String RANDOM = "random";
@Field static final String SEQUENTIAL = "sequential";
@Field static final String STAGGER = "Stagger";



void debug(String msg) {
    if( debugSpew ) {
        log.debug(msg)
    }
}

void warn(String msg) {
    log.warn(msg)
}

void error(Exception ex) {
    log.error "${ex} at ${ex.getStackTrace()}"
}

void error(String msg) {
    log.error msg
}


// Settings hold Groovy map literals like "[hue:82, saturation:100, level:100]";
// convert to JSON the same way the picker JS does, then parseJson.
// A value that can't be parsed (e.g. "[object Object]" left behind by the
// browser) is logged with its setting name and treated as unset.

// Lights are addressed by setting name (device0, device1...).
private hydrateDevice(deviceID) {
    return settings[deviceID];
}

// Color settings hold Groovy map text like "[hue:82, saturation:100, level:100]".
@Field static final String TRASH = "&#128465;"

// Color picker helpers, injected inline so no File Manager file is needed.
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

// #region Utility Methods
private HSVtoRGB(Map hsv) {
    float r, g, b, i, f, p, q, t;
    float s = ( hsv?.saturation ?: 0 ) / 100;
    float v = ( hsv?.level ?: 0 ) / 100;
    float h = ( hsv?.hue ?: 0 ) / 100;
    i = Math.floor(h * 6);
    f = h * 6 - i;
    p = v * (1 - s);
    q = v * (1 - f * s);
    t = v * (1 - (1 - f) * s);
    switch (i % 6) {
        case 0: r = v; g = t; b = p; break;
        case 1: r = q; g = v; b = p; break;
        case 2: r = p; g = v; b = t; break;
        case 3: r = p; g = q; b = v; break;
        case 4: r = t; g = p; b = v; break;
        case 5: r = v; g = p; b = q; break;
    }
    return "#" +
        [ r, g, b ].collect{
            def num = (int) Math.round(it * 255);
            String.format("%02x", num)
        }.join();
}

// #endregion
