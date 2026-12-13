# Start here (Pashvinder)

Total manual work: 4 steps. Koi Android knowledge nahi chahiye.

## 1. Supabase project (5 min)
1. supabase.com par free account banao, New Project.
2. Authentication > Sign In / Providers > Email: **Confirm email OFF** karo, save. (Zaroori, warna signup fail hoga.)
3. Project Settings > API Keys se copy karo: **Project URL** aur **anon / publishable key**.
   `service_role` / secret key kabhi mat dena.

## 2. Antigravity
Is poore folder ko ek empty folder mein unzip karo, Antigravity mein open karo, aur agent ko ye paste karo:

> Read 00_MASTER_PROMPT.md and every file it lists, then build the app and give me the APK.

Jab maange, URL aur anon key paste karo. Terminal commands / downloads approve karo (pehli baar kuch GB download hoga, stable Wi-Fi rakho).

Antigravity ki settings mein **browser access ON** rakho. Jab browser mein GitHub ya Supabase login aaye, password khud daalo.

## Har nayi request ke saath ye line lagao
> Follow 00_MASTER_PROMPT.md. Use the browser if needed, keep the USLOOP theme and logo, then commit and push to https://github.com/Pashvinder/usloop.git. Task: <apna kaam likho>

## 3. Database
Agent `supabase/schema.sql` banayega. Supabase > SQL Editor mein paste karke Run.
(Agar Antigravity mein Supabase MCP connect hai to agent khud kar dega.)

## 4. APK install
`release/USLOOP.apk` phone par bhejo (USB / Drive), tap karo, "Install unknown apps" allow karo.
Friend ko bhi yahi APK bhejo.

## Free plan ki limits
- 1 GB storage, 50 MB per file, 5 GB download per month. Shared videos isme jaldi bhar sakte hain (lagbhag 1 ghante se kam ka total shared video).
- Project 1 hafta use na ho to pause ho jata hai; dashboard se Resume.
- "Lifetime" copy tumhare phone par rehti hai. App uninstall karne se pehle gallery mein save karo.

## Agar kuch toot jaye
Agent ko likho: "Run the checklist in 07_BUILD_AND_QA.md again. This failed: <kya hua>". Screenshot bhi do.
