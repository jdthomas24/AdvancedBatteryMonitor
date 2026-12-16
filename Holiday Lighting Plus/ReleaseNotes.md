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
