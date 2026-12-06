SAHU KIRANA EMPLOYEE PICKING APP

GitHub repository ke root mein employee.html, employee-manifest.webmanifest, employee-sw.js aur icons folder upload karein. Customer index.html ko replace na karein.

Supabase SQL Editor mein SUPABASE_SETUP.sql run karein. Ye maana gaya hai ki public.orders table mein id, created_at, status aur items (JSON array) columns hain. Item JSON mein product_name/name, quantity aur image_url/image/photo hona chahiye. Agar aapke orders table ke column names alag hain to SQL ko uske hisaab se badalna hoga.

Employee login: Supabase Auth mein employee user banayein, phir employee_profiles mein uska user_id aur display_name insert karein. can_adjust_items=false default hai. Owner app/authorized admin is flag ko true karke quantity edit permission de sakta hai.

Employee screen customer name, phone, address, location, payment details ya total bill read/display nahi karti. Orders secure RPC se sanitized form mein milte hain. Rider/owner app ke liye orders.accepted_by_employee_name aur status fields available hain.

Important: Existing customer checkout must write orders into public.orders and status New. SQL run karne se pehle backup lein. Supabase table/schema ka exact match verify karna zaroori hai.
