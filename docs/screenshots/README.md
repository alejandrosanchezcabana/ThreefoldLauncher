# Screenshots

Screenshots of Threefold Launcher for showing it to people and for the [Play Store listing](../store/README.md). All seven use the Yōbi wallpaper, one day of the week each, so the set runs Monday to Sunday.

| | Day | Shows |
| --- | --- | --- |
| <img src="1-monday.png" width="160" alt="Main page on Monday, light"> | Monday, light | Main page at 9:41: Industrial clock, weather, a world clock widget, the Work scene's favorites |
| <img src="2-tuesday.png" width="160" alt="Main page on Tuesday evening, dark"> | Tuesday, dark | The same home screen at 20:15: the Evening scene has taken over the favorites |
| <img src="3-wednesday.png" width="160" alt="App list on Wednesday"> | Wednesday, light | The A-Z app list, with tag chips |
| <img src="4-thursday.png" width="160" alt="Transit clock on Thursday, dark"> | Thursday, dark | The Transit clock |
| <img src="5-friday.png" width="160" alt="Scenes sheet on Friday"> | Friday, light | The Scenes sheet |
| <img src="6-saturday.png" width="160" alt="Departure board clock on Saturday"> | Saturday, light | The Departure board clock, with only the default favorites at the weekend |
| <img src="7-sunday.png" width="160" alt="HUD clock on Sunday evening, dark"> | Sunday, dark | The HUD clock in the evening |

They're full-screen captures at 1344×2992, so they show the status and gesture bars. The Play Store takes them as they are: it wants 24-bit PNGs with no alpha channel, no more than 2.3 times as tall as they are wide. `screencap` writes an alpha channel, so remove it from a new capture.

## Retaking them

Retake them when the home screen changes enough that these no longer match it. They were shot on the `Pixel_9_Pro_XL` emulator (API 36, Play Store image) with a debug build:

1. Boot the emulator, install the build and make Threefold the home app.
2. Push [`setup.json`](setup.json) to the emulator's Downloads folder and import it from **About → Import settings**. It holds the favorites (Default, plus Work on weekdays 8:00–18:00 and Evening every day 19:00–23:30), tags, the Industrial style and the Yōbi design.
3. Long-press the clock and pick Yōbi → **Follow theme (home screen)** so the live wallpaper is set. In the same sheet turn on **Show weather** and allow location when asked.
4. Give the launcher a location for the weather. The emulator has none until one is mocked:
   ```bash
   adb shell appops set com.android.shell android:mock_location allow
   adb shell cmd location providers add-test-provider fused
   adb shell cmd location providers set-test-provider-enabled fused true
   adb shell cmd location providers set-test-provider-location fused --location 40.4168,-3.7038
   ```
5. In the Clock app add Tokyo, New York and London, then add Clock's **World** widget to the widget row.
6. Let the weather load with the real time, then set the clock for each shot (the date picks the Yōbi day), switch dark mode, and turn on the status bar's demo mode for a clean status bar:
   ```bash
   adb shell settings put global auto_time 0
   adb shell cmd alarm set-time <epoch millis>
   adb shell cmd uimode night yes
   adb shell settings put global sysui_demo_allowed 1
   adb shell am broadcast -a com.android.systemui.demo -e command enter
   adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0941
   adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false
   adb exec-out screencap -p > 1-monday.png
   ```

Don't force-stop the launcher while the live wallpaper is set: Android drops the wallpaper with it, and it has to be picked again.
