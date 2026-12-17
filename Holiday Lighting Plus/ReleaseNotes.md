**Release: Holiday Lighting Plus v1.0.9**
Holidays you don't use can be turned off and tucked away, the list is more compact, and color samples show the real shades.

**Problem:**
- Every holiday filled the main page, even ones you don't plan to use, two per row with long descriptions.
- The dots in the color lists were emoji, which only come in a few colors, so Lime, Green and Mint all showed the same green dot.

**The Fix:**
- Each holiday has **Use this holiday** at the top of its page. Turned-off holidays keep their settings but don't show.
- On the main page, turned-off holidays move to a **Turned off** group that starts collapsed.
- **Holiday schedule** has **Turn holidays off or on** to switch several at once.
- The holiday list shows three per row with just the date.
- The color lists show names only, and a **Color samples** chart beside them shows every color in its real shade, with your picks checked.

**Action needed:**
- Update through HPM.

---

**Release: Holiday Lighting Plus v1.0.8**
Holidays now live inside the app, so adding a whole list no longer fills the Apps page.

**Problem:**
- Each holiday was its own app. Adding a list of 17 holidays put 17 rows under Holiday Lighting Plus on the Apps page.
- A holiday's own times (new in 1.0.7) were saved but not used, so it still followed the app schedule.

**The Fix:**
- Holidays are kept inside Holiday Lighting Plus and listed on its main page in date order, two per row, with when each one shows next.
- Tapping a holiday opens the same five-step page as before. **Add a holiday** opens a new one.
- **Remove this holiday** is at the bottom of each holiday page. **Holiday schedule** has **Remove holidays** to remove several at once.
- A holiday you add but never set up is dropped when you go back to the main page.
- A holiday's own times are now used.
- Existing holidays move into the app the first time you open it. Their settings come with them and the old holiday apps are removed.

**Action needed:**
- Update through HPM, then open Holiday Lighting Plus once so your holidays move in.
- The "Holiday Lighting Plus - Holiday" app code is no longer used after that. HPM keeps it for this release; it will be dropped in a later one.

---

**Release: Holiday Lighting Plus v1.0.7**
Each holiday can have its own times, lights and switches, and switches now turn on before the colors.

**Problem:**
- Every holiday used the same times, all the lights and all the extra switches from the main page.
- The extra switches were turned on after the colors were sent. When a smart switch powers the lights, the colors went to lights that were still off.

**The Fix:**
- New step **2. When it shows**: **Same as the app**, or **Its own times** (sunrise, sunset or a set time, with offsets). For example Christmas 8:00 to 10:00 AM and Halloween at sunset.
- New step **4. Lights & switches**: **All the app's lights** or **Only some of them**, and **Same as the app**, **Different switches** or **No switches**.
- Lights a holiday doesn't use are left alone. Only the lights the app changed are turned off or restored afterward.
- Switches turn on first. If any were off, the app waits before setting colors: **Wait after turning switches on** on the main page, 5 seconds by default. Those switches turn off when the holiday ends.
- The holiday's status card shows the times it uses.

**Action needed:**
- Update through HPM. Existing holidays keep using the app's times, lights and switches until you change them.

---

**Release: Holiday Lighting Plus v1.0.6**
Two color lists with colored dots, more colors, and a color change speed for each holiday.

**Problem:**
- All colors were in one long list with no sample next to each name.
- How fast colors change could only be set once for every holiday.

**The Fix:**
- Colors are split into two lists side by side: **Whites, warm colors & pinks** and **Greens, blues & purples**.
- Each color has a colored dot by its name. Your picked colors show as swatches under **Your colors**.
- 29 colors, new: Peach, Gold, Coral, Crimson, Hot Pink, Lime, Mint, Royal Blue and Lavender.
- New **Change every** in step 2 when colors shuffle or step through: 15 seconds to 3 hours, or **App default** (the speed in Holiday schedule, now called **Default color change speed**).
- Everyday lighting's color list has the dots and new colors too.

**Action needed:**
- Update through HPM. Colors you already picked move into the right list on their own.

---

**Release: Holiday Lighting Plus v1.0.5**
Holidays are one page again, in three simple steps, and colors are picked by name.

**Problem:**
- Splitting a holiday into Date and Colors pages meant extra taps to set up one holiday.
- The color field showed "[object Object]", and picking a color took a swatch, a preset list and a value field that didn't stay in sync.
- The two app files had nearly the same name.

**The Fix:**
- Each holiday is one page: **1. Which holiday**, **2. Colors**, **3. Try it**, with the status card at the top.
- **Colors** is one list of named colors. For any other shade, type hex codes in **Custom colors** (like #FF8800). The chosen colors show as swatches.
- Plain wording for the pattern: "They don't, set once", "Shuffle every few minutes" or "Step through in order", plus **Mix the colors across the lights**. "One at a time" only shows when colors change.
- Everyday lighting picks its color the same way.
- Files are now **ParentApp.groovy** and **HolidayApp.groovy**. The app names in Hubitat don't change.

**Action needed:**
- Update through HPM. Colors you already picked move into the new list (or Custom colors) on their own.
- In the repo, remove HolidayLightingPlus.groovy, HolidayLightingPlusHoliday.groovy and holiday-lights.groovy.

---

**Release: Holiday Lighting Plus v1.0.4**
Holiday pages are split into Date and Colors, and a holiday is either built-in or your own date.

**Problem:**
- Picking a built-in holiday also filled in Type, Month and Day below it, so the date was asked for twice and was easy to break.
- Picking one didn't always apply cleanly: the name could stay the same and Type could come up blank.
- Everything for a holiday sat on one long page.

**The Fix:**
- Each holiday opens to a short summary: its date and next occurrence, a **Date** page, a **Colors** page with swatches, and **Test**.
- On **Date**, choose **A built-in holiday** (one list, dates worked out every year, optional name) or **My own date** (same date every year, a weekday of a month, or based on Easter, Passover or Rosh Hashanah).
- Built-in holidays store only which holiday they are, so their dates can't get out of step.
- **Also show the evening before** is one switch under Options.

**Action needed:**
- Update through HPM. Holidays added from a list switch to built-in on their own. Holidays you set up by hand keep their date as **My own date**.

---

**Release: Holiday Lighting Plus v1.0.3**
Pick a holiday from a list and its dates are worked out every year. One-day holidays now show one day.

**Problem:**
- A one-day holiday like Christmas showed as two days (Dec 24 to Dec 25), because "Also show the day before" was on by default.
- Holidays that move each year (Thanksgiving, Easter, Mother's Day) meant knowing the rule, like "4th Thursday of November", and setting it by hand.
- The built-in lists had Veterans Day on October 11 and Pentecost one day late.

**The Fix:**
- New **Pick a holiday** list at the top of each holiday with 31 holidays in calendar order. Picking one fills in the name and the date rule, so it's right every year. Your colors are kept if you already added some.
- **Also show the evening before** (like Christmas Eve) is now off by default.
- New **Seasons** list (Christmas Season, Pride Month), and more holidays: Martin Luther King Jr. Day, Mardi Gras, Ash Wednesday, Palm Sunday, Good Friday, Cinco de Mayo, Mother's Day, Father's Day, Yom Kippur, Christmas Eve, New Year's Day and New Year's Eve.
- Veterans Day is November 11 and Pentecost is 49 days after Easter.

**Action needed:**
- Update through HPM.
- Holidays you already made keep their "day before" setting. Open one and turn off **Also show the evening before** if you want just the day.

---

**Release: Holiday Lighting Plus v1.0.2**
Cleaner setup pages, a status card, Tips & Troubleshooting, and a color picker that works in the newer hub UI.

**Problem:**
- The main page asked for a name, mixed setup and options, and didn't say whether anything was showing.
- The Advanced page was a long list of plain settings with no grouping or explanations.
- There was no help page or support link like the other integrations have.
- The color picker relied on page scripts, which the newer hub UI doesn't run, so picking a color could do nothing.

**The Fix:**
- **Status card** at the top of the main page: what's showing now, the next holiday, or what's still missing (lights, holidays, schedule), plus **View logs**.
- **Lights** and **Also turn on during holidays** are on the main page. The app names itself, so there's no name to set.
- **Holiday schedule** shows its times in the main page summary. Start and stop each sit on one row with their time or offset.
- **Everyday lighting** and **Advanced** are grouped into short sections with one-line hints: Restore lights, Holiday switch, Pause, Hub variables, Logging.
- New **Tips & Troubleshooting** page (how it works, setup, dates, colors, holiday switch, restore, what to check), a **Setup guide** link and **Buy Me a Coffee**.
- Each holiday color has a swatch, a **Preset** list and the color value. Presets work without any page scripts.
- Holiday pages show the next dates at the top, with Add color, Remove and Test buttons.

**Action needed:**
- Update through HPM. Settings and holidays carry over. Open each holiday and tap Done once if a color looks off.

---

**Release: Holiday Lighting Plus v1.0.1**
Holidays are now their own apps nested under Holiday Lighting Plus, and setup is cleaner.

**Problem:**
- All holidays lived inside one app, behind several layers of pages.
- The required Update Frequency field had no default, so other changes (like picking a time) wouldn't save until it was set.
- Setup pages had small print, long help text and a long list of modes always showing.
- A single-day holiday always included the day before, even for a morning-only display.

**The Fix:**
- Each holiday is a child app (**Holiday Lighting Plus - Holiday**) listed on the main page. Add one, or add a whole list (United States, Christian, Jewish) from **Holiday schedule and options**.
- Lights, holiday times, color change speed, extra switches, everyday lighting and Advanced options are set once in the parent.
- Each holiday has its name, dates, colors, color pattern and a 60 second **Test** button on one page.
- New **Also show the day before** switch on single-day holidays (on by default, same as before).
- **Change colors every** defaults to 5 minutes and no longer blocks other changes.
- Normal size text, shorter help, and modes hidden behind an **Also show during certain modes** switch.
- The main page shows the holiday showing now or coming up next.

**Action needed:**
- Update through HPM. The holiday child app installs with it.
- Holidays made in v1.0.0 don't carry over. Your lights and other settings stay; add your holidays again (or import a list).

---

**Release: Holiday Lighting Plus v1.0.0**
First release, based on Mike Bishop's Holiday Lighting.

**Problem:**
- The original needs a separate library and a color picker file in File Manager.
- Lights had to be picked one at a time.
- When the show ended, lights just turned off instead of going back to how they were.
- Holiday lights ran on schedule alone, with no way to have a switch or rule start them.

**The Fix:**
- Color tools and the color picker are built in, so the app is the only thing to install.
- All RGB lights are picked in one list.
- New **Restore Lights Afterward** option puts each light back (on/off, level, color or color temperature) when holiday or illumination lighting ends.
- New **Holiday Switch** option: pick a switch, or let the app create one for rules. Holiday lights only show while it's on and inside the holiday schedule.

**Action needed:**
- New app: install it, set up an instance, then remove the original Holiday Lighting instance if you were using it.

Thanks to Mike Bishop for the original Holiday Lighting app (MIT License).
