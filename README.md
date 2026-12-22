# QuenchKwest

An Android water tracker with a cat, plus a companion app for Pixel Watch.

## Install the watch app

The phone and watch apps must come from the same release, or they can't talk to each other.

1. Update QuenchKwest on the phone, and open it once.
2. Download `QuenchKwest-watch-v….zip` from the same release on a computer and unzip it.
3. On the watch, open **Settings > System > About > Versions** and tap **Build number** seven times.
4. Open **Settings > Developer options**, then turn on **ADB debugging** and **Wireless debugging**. The watch and computer need the same Wi-Fi.
5. In **Wireless debugging**, tap **Pair new device**, then run this with the address and code it shows:

   ```bash
   adb pair ADDRESS:PORT
   ```

6. Go back one screen and connect with the address shown there. Its port is different:

   ```bash
   adb connect ADDRESS:PORT
   ```

7. Install it:

   ```bash
   adb -s ADDRESS:PORT install -r QuenchKwest-watch.apk
   ```

8. Turn Wireless debugging off again. To add the tile, swipe to the end of the tiles on the watch and tap **Add tile**.
