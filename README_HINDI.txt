SAHU KIRANA EMPLOYEE APP – UPDATED PACKAGE

Is package me employee.html, PWA manifest, service worker aur icons hain.

1) Supabase SQL Editor me SUPABASE_ORDER_EMPLOYEE_SETUP.sql ka poora updated SQL run karein. Live database ka backup pehle lein.
2) GitHub repository ke root me employee.html, employee-manifest.webmanifest, employee-sw.js, employee-icons/ aur updated SQL upload karein. index.html (Customer App) ko replace na karein.
3) Employee account aur employee_profiles row pehle ki tarah banayein.
4) Employee app HTTPS par employee.html se kholein. Login ke baad Go Online dabayein.
5) Android Chrome menu > Add to Home screen / Install app se PWA install ho sakta hai.

FEATURES: zoom gesture disabled; Online/Offline; first-accept database locking; online staff ko New orders; accepted order sirf accept karne wale ko. Foreground me new order sound; app hidden hone par browser notification permission ho to local notification.

IMPORTANT LIMITATION: Real push notification aur sound jab app poori tarah band/terminated ho, is package se abhi complete nahi hai. Service worker push handler included hai, lekin background push ke liye VAPID keys, push subscription save endpoint, secure server/Edge Function aur order-insert trigger configure karna hoga. Polling/sound tabhi chalta hai jab app open/background me browser process chal raha ho. Android OS battery restrictions bhi asar kar sakti hain.

Online status ko app logout par OFFLINE kiya jata hai. Agar phone force-stop/offline ho jaye to status stale reh sakta hai; owner presence cleanup/heartbeat baad me add karna hoga.


SAHU KIRANA CUSTOMER FEATURE UPDATE
1. Netlify/GitHub ke root index.html ko updated version se replace karein.
2. Android APK ke liye app/src/main/assets/index.html bhi isi version se sync hai.
3. Supabase SQL Editor mein SUPABASE_CUSTOMER_FEATURES_UPDATE.sql ek baar run karein.
4. Coupon SAHU10: items subtotal ₹199 ya zyada par 10% off, maximum ₹50.
5. Cart ab isi device/browser mein reload ke baad bhi saved rahega.
6. Wishlist, deals rail aur product sorting customer app mein included hain.
NOTE: Online payment gateway abhi integrate nahi hai; Online Payment selection sirf Pending status rakhta hai. COD kaam karta hai.
