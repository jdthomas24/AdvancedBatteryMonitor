# Holiday Lighting Plus

Themed light shows on RGB lights for holidays, plus normal illumination the rest of the year.

Based on [Holiday Lighting](https://github.com/MikeBishop/hubitat-holiday) by Mike Bishop, used under the MIT License (see `LICENSE`). All the original holiday, color and illumination features are here. This version adds:

- **Self-contained.** The color tools library and the color picker are built in. Nothing else to install, no File Manager file.
- **One light list.** Pick all your RGB lights at once.
- **Restore lights afterward.** Each light's on/off state, level and color (or color temperature) is saved right before the app changes it, and put back when holiday or illumination lighting ends. Off by default.
- **Holiday switch.** Holiday lights only show while the switch is on **and** the day and time are inside the holiday schedule. Pick any switch, or let the app create a virtual switch for Rule Machine. Off by default.

## Install

**HPM:** Install, then "From a URL", and paste:

```
https://raw.githubusercontent.com/jdthomas24/Hubitat-Apps-Drivers/main/Holiday%20Lighting%20Plus/packageManifest.json
```

**Manual:** Apps Code, New App, Import, and paste:

```
https://raw.githubusercontent.com/jdthomas24/Hubitat-Apps-Drivers/main/Holiday%20Lighting%20Plus/HolidayLightingPlus.groovy
```

Then Apps, Add User App, **Holiday Lighting Plus**.

## Setup

1. **RGB Device Selection:** pick your lights.
2. **Holiday Displays:** set the times, then import a holiday list or add your own, and pick colors.
3. **Non-Holiday Illumination:** optional everyday lighting and motion, contact or lock triggers.
4. **Advanced Options:** restore, holiday switch, pause switch and hub variables.

## Holiday switch example

Christmas Day, holiday times 8:00 to 10:00 AM, holiday switch = Breakfast Light.

- Breakfast Light on at 8:30 on Christmas Day: holiday lights start.
- Breakfast Light off: holiday lights stop (and restore, if that's on).
- 10:00 AM: holiday lights stop even if the switch is still on. The app never turns the switch off itself.
- Any other day: the switch does nothing here.

**Test Holiday** always runs for 60 seconds, whatever the switch is doing.

## Coming from Mike's Holiday Lighting

This is a separate app (namespace `jdthomas24`), so it installs next to the original without a conflict. Settings don't carry over: set up a new instance, check it, then remove the old one.
