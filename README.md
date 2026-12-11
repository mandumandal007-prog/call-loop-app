# Call Loop

Ek chhota Android app: ek phone number aur ek time set karo, app us number par baar baar call karta rahega - jab tak tum app me STOP na dabao.

## Kaise chalta hai

- Call khatam hone ke baad app itni der wait karta hai jitna tumne set kiya, phir dobara call lagata hai.
- Loop phone ke background me chalta hai, ek chhota notification dikha kar (Android ke bina notification background me kuch chalne nahi deta).
- Notification me STOP ka button hai, aur app me bada STOP button hai.
- "Kitni call ke baad rukna hai" me 0 daalo to loop kabhi khud nahi rukega.

## APK kahan se milegi

Har build par APK yahan milti hai:

`Releases` tab -> `v1.1.0` -> `call-loop.apk`

## Phone me pehli baar setup (ek hi baar)

1. APK download karke install karo. Play Protect ka warning aaye to "Install anyway" dabao.
2. App kholo, number daalo (jaise 1991), time set karo (1 minute default hai).
3. Teen permission ON karo - app ke andar hi tap karke:
   - **Call permission** - call lagane ke liye
   - **Display over other apps** - iske bina Android background se call nahi lagne deta
   - **Battery: no restriction** - warna Realme/Oppo background me app ko maar deta hai
4. START dabao.

Realme/Oppo phone me extra: Settings -> Battery -> App battery management -> Call Loop -> **Allow background activity** ON karo, aur Settings -> Apps -> Call Loop -> **Auto-start** ON karo.

## Dhyan rakho

- Lagatar bahut saari calls se operator ka number spam me daal sakta hai.
- IVR numbers (jaise 1991) khud call kaat dete hain - app phir se call laga dega.

## Build

GitHub Actions par har push par APK banti hai (`.github/workflows/build.yml`) aur release me upload hoti hai.

## Default dialer (v1.1)

App me ek row hai **Default dialer banao**. Us par tap karo aur Android ke dialog me allow karo. Uske baad:

- Call ka screen app khud dikhayega (number, Cut, Mute, Speaker) - phone ka apna in-call screen nahi aayega.
- Aa rahi call bhi app ke apne screen par dikhegi, Answer/Decline ke saath.
- Ye optional hai. Default dialer na banao to sab kuch pehle jaisa chalta rahega.

Dhyan rakho: ek time par phone me sirf ek hi default dialer ho sakta hai. Wapas phone ka normal dialer chahiye to wahi row phir tap karo.

## Pehle wali app install ki thi?

v1.1 ka signing key badal gaya hai, isliye pehle **purani Call Loop uninstall karo**, phir nayi APK install karo. Warna phone "App not installed" bolega.
