const sb = window.supabase.createClient(window.SUPABASE_URL, window.SUPABASE_ANON_KEY);
const $ = id => document.getElementById(id);
const show = (id,on=true)=>$(id).classList.toggle('hidden',!on);
function toast(s){$('toast').textContent=s;$('toast').style.display='block';setTimeout(()=>$('toast').style.display='none',2800)}
function esc(v){return String(v??'').replace(/[&<>\"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','\"':'&quot;',"'":'&#39;'}[c]))}
function money(n){return '₹'+Number(n||0).toLocaleString('en-IN')}
let user=null, profile=null, activeTab='home';
let orderPollTimer=null, orderLoadBusy=false;

$('loginForm').onsubmit=async e=>{e.preventDefault();const {data,error}=await sb.auth.signInWithPassword({email:$('email').value.trim(),password:$('password').value});if(error)return toast(error.message);user=data.user;await boot()};
$('forgotBtn').onclick=async()=>{const email=$('email').value.trim();if(!email)return toast('पहले Email लिखें');const {error}=await sb.auth.resetPasswordForEmail(email,{redirectTo:location.origin+location.pathname});toast(error?error.message:'Password reset email भेज दिया गया है')};
$('logoutBtn').onclick=async()=>{await sb.auth.signOut();location.reload()};
$('profileBtn').onclick=()=>showPendingProfileForm();
$('onlineToggle').onchange=async e=>{if(!profile?.store_id){e.target.checked=false;return toast('पहले Admin से Store assign करवाएँ')}const {error}=await sb.from('profiles').update({is_online:e.target.checked}).eq('id',user.id);if(error){e.target.checked=!e.target.checked;return toast(error.message)}$('statusPill').textContent=e.target.checked?'ONLINE':'OFFLINE';$('statusPill').classList.toggle('on',e.target.checked)};
document.querySelectorAll('[data-tab]').forEach(b=>b.onclick=()=>openTab(b.dataset.tab));
async function boot(){show('authView',false);show('logoutBtn');const {data,error}=await sb.from('profiles').select('*,stores(name)').eq('id',user.id).maybeSingle();if(error){toast(error.message);return}profile=data;if(!profile){show('pendingView');show('dashboardView',false);return}if(profile.status!=='approved'){show('pendingView');show('dashboardView',false);return}show('pendingView',false);show('dashboardView');show('bottomNav');$('staffName').textContent=profile.full_name||user.email;show('adminTile',['super_admin','manager'].includes(profile.role));$('storeName').textContent=profile.stores?.name||'Store assign होना बाकी';$('onlineToggle').checked=!!profile.is_online;$('statusPill').textContent=profile.is_online?'ONLINE':'OFFLINE';$('statusPill').classList.toggle('on',!!profile.is_online);await loadOrders();if(orderPollTimer)clearInterval(orderPollTimer);orderPollTimer=setInterval(()=>{if(user&&profile?.status==='approved')loadOrders()},5000);if(['super_admin','manager'].includes(profile.role))openTab('admin')}
async function loadOrders(){if(orderLoadBusy)return;orderLoadBusy=true;try{const {data,error}=await sb.from('orders').select('id,status,created_at,items,accepted_by,accepted_by_name').in('status',['available','pending','new','New','NEW','accepted','Accepted','picking','Picking','packing','Packing']).order('created_at',{ascending:false}).limit(30);if(error){$('ordersList').innerHTML='<p class="muted">Orders load नहीं हुए: '+error.message+'</p>';return}renderOrders(data||[])}finally{orderLoadBusy=false}}
function renderOrders(rows){$('ordersList').innerHTML=rows.length?rows.map(o=>`<div class="order"><b>Order #${esc(o.id)}</b><p class="muted">${esc(o.status)} · ${new Date(o.created_at).toLocaleString('en-IN')}</p><small>${Array.isArray(o.items)?o.items.length+' items':'Order items'}</small><button onclick="takeOrder('${o.id}')">${['available','pending','new','New','NEW'].includes(o.status)?'Accept Order':'Open Picking'}</button></div>`).join(''):'<p class="muted">अभी कोई नया ऑर्डर नहीं है।</p>'}
window.takeOrder=async id=>{const {data,error}=await sb.rpc('claim_order',{p_order_id:id});if(error)return toast(error.message);toast('Order assign हो गया');await loadOrders();openTab('orders')};
async function openTab(tab){activeTab=tab;const p=$('contentPanel');p.innerHTML='<h3>'+({home:'आज का काम',orders:'My Orders',shifts:'Shift Booking',attendance:'Attendance',earnings:'Earnings',profile:'My Profile',support:'Help & Support',admin:'Admin Panel'}[tab]||'Dashboard')+'</h3><div id="tabBody"><p class="muted">Loading...</p></div>';if(tab==='orders'){await loadOrders();return}if(tab==='profile'){p.querySelector('#tabBody').innerHTML=`<form id="profileForm"><label>पूरा नाम<input id="pname" value="${profile?.full_name||''}" required></label><label>मोबाइल नंबर<input id="pphone" value="${profile?.phone||''}"></label><label>आधार/ID दस्तावेज़ (PDF/JPG)<input id="docs" type="file" accept="image/*,.pdf"></label><button class="primary">Save Profile</button></form>`;$('profileForm').onsubmit=saveProfile;return}if(tab==='shifts'){const {data}=await sb.from('shifts').select('*').gte('shift_date',new Date().toISOString().slice(0,10)).order('shift_date').limit(20);p.querySelector('#tabBody').innerHTML=(data||[]).map(s=>`<div class="order">${s.shift_date} · ${s.start_time} - ${s.end_time}<button onclick="bookShift('${s.id}')">Book</button></div>`).join('')||'अभी कोई shift उपलब्ध नहीं';return}if(tab==='attendance'){p.querySelector('#tabBody').innerHTML='<button class="primary" onclick="markAttendance(\'check_in\')">Check In</button><button class="primary" onclick="markAttendance(\'check_out\')">Check Out</button>';return}if(tab==='earnings'){const {data}=await sb.from('earnings').select('*').eq('employee_id',user.id).order('created_at',{ascending:false}).limit(50);p.querySelector('#tabBody').innerHTML=(data||[]).map(x=>`<div class="order">${new Date(x.created_at).toLocaleDateString('en-IN')} <b>${money(x.amount)}</b> · ${x.description||''}</div>`).join('')||'अभी earnings उपलब्ध नहीं';return}if(tab==='support'){p.querySelector('#tabBody').innerHTML='<p>सहायता के लिए अपने Store Manager से संपर्क करें।</p><label>समस्या लिखें<textarea id="ticketText" style="width:100%;padding:12px;border:1px solid #ddd;border-radius:10px"></textarea></label><button class="primary" onclick="sendTicket()">Submit Ticket</button>';return}
if(tab==='admin'){if(!['super_admin','manager'].includes(profile?.role)){p.querySelector('#tabBody').textContent='Access denied';return}const {data,error}=await sb.from('profiles').select('id,full_name,phone,status,role,is_online,created_at').order('created_at',{ascending:false});if(error){p.querySelector('#tabBody').textContent=error.message;return}const rows=data||[];p.querySelector('#tabBody').innerHTML=`<p class="muted">एक स्टोर · ${rows.length} अकाउंट</p>`+rows.map(x=>`<div class="order"><b>${esc(x.full_name||'नाम नहीं')} </b><small>${esc(x.role||'picker')} · ${esc(x.status)} · ${x.is_online?'ONLINE':'OFFLINE'}</small><p>${esc(x.phone||'')}<br><small>${x.id===user.id?'आपका अकाउंट':''}</small></p>${x.id!==user.id?`<label>Status <select id="st_${x.id}"><option value="pending" ${x.status==='pending'?'selected':''}>Pending</option><option value="approved" ${x.status==='approved'?'selected':''}>Approved</option><option value="suspended" ${x.status==='suspended'?'selected':''}>Suspended</option><option value="rejected" ${x.status==='rejected'?'selected':''}>Rejected</option></select></label><label>Role <select id="rl_${x.id}"><option value="picker" ${x.role==='picker'?'selected':''}>Picker / Staff</option>${profile.role==='super_admin'?`<option value="manager" ${x.role==='manager'?'selected':''}>Manager</option><option value="super_admin" ${x.role==='super_admin'?'selected':''}>Super Admin</option>`:''}</select></label><button onclick="saveStaff('${x.id}')">Save</button>`:''}</div>`).join('')||'अभी कोई स्टाफ नहीं है';return}}
function showPendingProfileForm(){
 const box=$('pendingProfileForm');
 box.classList.remove('hidden');
 box.innerHTML=`<form id="pendingProfileFormElement"><label>पूरा नाम<input id="pendingName" value="${esc(profile?.full_name||'')}" required></label><label>मोबाइल नंबर<input id="pendingPhone" type="tel" value="${esc(profile?.phone||'')}" required></label><label>पहचान दस्तावेज़ (PDF/JPG/PNG, optional)<input id="pendingDoc" type="file" accept="image/*,.pdf"></label><button class="primary" type="submit">जानकारी जमा करें</button></form>`;
 $('pendingProfileFormElement').onsubmit=submitPendingProfile;
}
async function submitPendingProfile(e){
 e.preventDefault();
 const btn=e.submitter; if(btn){btn.disabled=true;btn.textContent='जमा हो रहा है...'}
 const full_name=$('pendingName').value.trim();
 const phone=$('pendingPhone').value.trim();
 let document_path=null;
 const f=$('pendingDoc').files[0];
 if(f){
   const safeName=f.name.replace(/[^a-zA-Z0-9._-]/g,'_');
   const path=user.id+'/'+Date.now()+'_'+safeName;
   const {error}=await sb.storage.from('employee-documents').upload(path,f,{upsert:false});
   if(error){if(btn){btn.disabled=false;btn.textContent='जानकारी जमा करें'}return toast('Document upload error: '+error.message)}
   document_path=path;
 }
 let result;
 if(profile){
   const patch={full_name,phone}; if(document_path)patch.document_path=document_path;
   result=await sb.from('profiles').update(patch).eq('id',user.id);
 }else{
   const row={id:user.id,full_name,phone,status:'pending',role:'picker',is_online:false};
   if(document_path)row.document_path=document_path;
   result=await sb.from('profiles').insert(row);
 }
 if(result.error){if(btn){btn.disabled=false;btn.textContent='जानकारी जमा करें'}return toast('Save error: '+result.error.message)}
 const {data,error}=await sb.from('profiles').select('id,full_name,phone,status,role,store_id,document_path').eq('id',user.id).maybeSingle();
 if(error){if(btn){btn.disabled=false;btn.textContent='जानकारी जमा करें'}return toast('Profile read error: '+error.message)}
 profile=data;
 $('pendingProfileForm').innerHTML='<p class="muted">आपकी जानकारी जमा हो गई है। Admin verification के बाद अकाउंट चालू होगा।</p>';
 toast('Profile जानकारी जमा हो गई');
}

async function saveProfile(e){e.preventDefault();let docUrl=null,f=$('docs').files[0];if(f){const path=user.id+'/'+Date.now()+'_'+f.name;const {error}=await sb.storage.from('employee-documents').upload(path,f,{upsert:false});if(error)return toast(error.message);docUrl=path}const patch={full_name:$('pname').value,phone:$('pphone').value};if(docUrl)patch.document_path=docUrl;const {error}=await sb.from('profiles').update(patch).eq('id',user.id);toast(error?'Save error: '+error.message:'Profile save हो गई');if(!error){const {data}=await sb.from('profiles').select('*,stores(name)').eq('id',user.id).single();profile=data;}}
window.bookShift=async id=>{const {error}=await sb.from('shift_bookings').insert({shift_id:id,employee_id:user.id});toast(error?error.message:'Shift book हो गई')};
window.markAttendance=async type=>{const {error}=await sb.from('attendance').insert({employee_id:user.id,event_type:type});toast(error?error.message:'Attendance दर्ज हो गई')};
window.sendTicket=async()=>{const msg=$('ticketText').value.trim();if(!msg)return toast('समस्या लिखें');const {error}=await sb.from('support_tickets').insert({employee_id:user.id,message:msg});toast(error?error.message:'Ticket भेज दी गई')};
sb.auth.getSession().then(async({data})=>{if(data.session){user=data.session.user;await boot()}});
sb.auth.onAuthStateChange(async(_event,session)=>{if(session){user=session.user}else{user=null}});
if('serviceWorker' in navigator)navigator.serviceWorker.register('./sw.js').catch(()=>{});

window.saveStaff=async id=>{const status=document.getElementById('st_'+id)?.value;const role=document.getElementById('rl_'+id)?.value;const {error}=await sb.rpc('admin_set_staff',{p_user_id:id,p_status:status,p_role:role});toast(error?error.message:'Staff details update हो गई');if(!error)openTab('admin')};
