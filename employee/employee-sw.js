const CACHE='sahu-employee-v2';
self.addEventListener('install',e=>{e.waitUntil(caches.open(CACHE).then(c=>c.addAll(['./employee.html','./employee-manifest.webmanifest'])));self.skipWaiting()});
self.addEventListener('activate',e=>e.waitUntil(self.clients.claim()));
self.addEventListener('push',e=>{let d={title:'SAHU KIRANA',body:'Naya order aaya hai',url:'./employee.html'};try{if(e.data)d={...d,...e.data.json()}}catch(_){}e.waitUntil(self.registration.showNotification(d.title,{body:d.body,icon:'./employee-icons/icon-192.png',badge:'./employee-icons/icon-192.png',tag:'sahu-new-order',renotify:true,data:{url:d.url}}))});
self.addEventListener('notificationclick',e=>{e.notification.close();e.waitUntil(clients.matchAll({type:'window',includeUncontrolled:true}).then(list=>{for(const c of list){if('focus'in c){c.navigate(e.notification.data?.url||'./employee.html');return c.focus()}}return clients.openWindow(e.notification.data?.url||'./employee.html')}))});
