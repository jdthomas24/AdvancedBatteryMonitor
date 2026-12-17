**Release: Holiday Lighting Plus v1.0.11**
Easier color picking, clearer steps, and Test now always puts things back.

**Problem:**
- Color names and their samples were in separate places, so you had to look back and forth.
- On a long holiday page it was hard to tell which step you were in.
- Test did nothing outside the holiday's showing hours (for example, at noon with a Sunset to 11:00 PM schedule).
- Test only restored the lights when Restore lights was on. Otherwise it turned the lights off after 60 seconds, even ones that were on before, and turned off the holiday's switches.

**The Fix:**
- Each color is its own switch with a real color dot next to the name, four across. Colors are used in the order shown.
- Each step on a holiday page has a **STEP 1** to **STEP 5** badge.
- Test runs any time of day.
- Test saves each light first and puts it back after 60 seconds, whether or not Restore lights is on. It only turns off switches the test turned on.
- Your picked colors carry over.

**Action needed:**
- Update through HPM.

---

