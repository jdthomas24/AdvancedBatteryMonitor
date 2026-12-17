**Release: Holiday Lighting Plus v1.0.12**
Colors now show right away when a holiday starts, then fade from one color to the next.

**Problem:**
- When a holiday started, or during Test, the lights changed color slowly one at a time. "Change the lights one at a time" (on for built-in holidays added from a list) spread even the first change over about a minute.
- Colors switched abruptly on each change, with no fade.

**The Fix:**
- When a holiday starts or you tap Test, every light gets its color at the same moment, with no fade. Shuffling or stepping through colors starts after that.
- New **Fade between colors** in step 3: no fade, or 1 to 10 seconds (2 seconds by default). Each color change after the first fades over that time.
- "Change the lights one at a time" now applies only to later changes.

**Action needed:**
- Update through HPM.
- Fading needs a bulb driver that supports a transition time with color changes (Hubitat's built-in Zigbee color drivers and Kasa do). Other bulbs switch instantly. If a bulb still fades slowly on the first change, check its own transition time in the device settings.

---

