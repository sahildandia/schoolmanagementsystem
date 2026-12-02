# Janta Memorial Academy – Fee Management

Single-school monthly fee management app (React + Vite + Supabase).

## Features
- Student and class fee management
- Monthly invoice generation (idempotent)
- Due date default 10th; one-time ₹15 fine after due date when balance remains
- Partial payments, oldest-due-first allocation, printable receipts
- Outstanding ledger, overdue list, CSV exports, dashboard
- Supabase Auth + role-based access via RLS

## Setup
1. Create a Supabase project.
2. Run `supabase/schema.sql` in Supabase SQL Editor.
3. Create the first Auth user in Supabase Authentication. Then insert their admin profile:
   `insert into public.staff_profiles(user_id,full_name,role) values('<AUTH_USER_UUID>','School Admin','admin');`
4. Copy `.env.example` to `.env.local` and set the Supabase Project URL and anon/publishable key.
5. Run `npm install && npm run dev`.
6. Deploy the `fees-app` folder to Vercel and add `VITE_SUPABASE_URL` and `VITE_SUPABASE_ANON_KEY` environment variables.

**Security:** Never use the Supabase service-role key in this frontend. The anon key is designed for browser use when RLS is enabled. Review the SQL policies and test with a non-admin account before using real student data.

## Fee rule
An invoice is generated once per student/month. Outstanding amounts remain on their original invoices (no duplicate carry-forward line). Fine is ₹15 once per invoice, not per day. The database function is run by an admin; schedule it server-side (e.g. Supabase Cron/Edge Function) for unattended monthly generation and overdue processing. The app also exposes manual admin actions.

## Online payments
Online is a recorded method placeholder only. No payment gateway is connected; do not mark gateway transactions paid until verified server-side.
