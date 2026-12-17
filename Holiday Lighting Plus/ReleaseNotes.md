**Release: Holiday Lighting Plus v1.0.16**
Test shows the colors changing.

**Problem:**
- During Test the lights got their first colors but didn't change after that.
- When a switch powers the lights, the 5-second power-up wait canceled the color changes Test had scheduled.
- With "Change the lights one at a time" on, each change was spread over a minute, so most of it landed after the test ended.

**The Fix:**
- Test schedules its color changes after the lights are powered up, every 10 seconds for the rest of the minute.
- Colors are no longer sent before the power-up wait ends.
- During Test all lights change together, so you can see the blend.
- The Test message says how often the colors will change.

**Action needed:**
- Update through HPM.

---

