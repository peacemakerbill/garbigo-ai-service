# Everything the assistant can do

The catalog has **146 abilities**. Each one is a fixed call to one Garbigo endpoint, limited to the roles ticked below. The assistant cannot call anything that is not on this page.

| Mark | Meaning |
|:--:|---|
| 🟢 | **Reads.** Runs at once. Only looks things up. |
| 🔵 | **Runs at once.** A small change that is easy to undo, such as opening a chat. |
| 🟠 | **Asks first.** Changes real data, so a confirmation card must be accepted. |
| 🔴 | **Asks first and needs a tick.** Moves money. Confirm plus an acknowledgement. |

The source of truth is `ToolCatalog.java`. When you add a tool there, add its row here too.

## In the app

1 ability

| | Ability | What it does | Client | Collector | Admin | Ops | Finance | Support |
|:--:|---|---|:--:|:--:|:--:|:--:|:--:|:--:|
| 🟢 | `open_screen` | Open a screen of the Garbigo app for the person, for example the wallet or the messenger. | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |

## Accounts and people (auth-service)

30 abilities

| | Ability | What it does | Client | Collector | Admin | Ops | Finance | Support |
|:--:|---|---|:--:|:--:|:--:|:--:|:--:|:--:|
| 🟢 | `admin_list_users` | List accounts with filters. |  |  | ✓ |  |  |  |
| 🟢 | `admin_user_overview` | User counts by role and state. |  |  | ✓ |  |  |  |
| 🟢 | `collector_application_stats` | How many applications are in each state. |  |  | ✓ | ✓ | ✓ | ✓ |
| 🟢 | `get_collector_application` | One application in full. |  |  | ✓ | ✓ | ✓ | ✓ |
| 🟢 | `get_my_profile` | The signed in person's own profile: name, role, contact details, verification. | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| 🟢 | `get_person` | A person's public profile with followers, likes and rating. | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| 🟢 | `get_reviews` | Reviews written about a person. | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| 🟢 | `list_collector_applications` | Applications from people who want to become collectors. |  |  | ✓ | ✓ | ✓ | ✓ |
| 🟢 | `list_collectors` | Find collectors, for example to choose one for a job. | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| 🟢 | `list_my_devices` | Devices the person has used to sign in, and which ones are trusted. | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| 🟢 | `list_my_followers` | The people who follow the signed in person. | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| 🟢 | `list_my_sessions` | Places the person is signed in right now. | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| 🟢 | `list_people_i_follow` | The people the signed in person follows. | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| 🟢 | `my_collector_application` | Where the person's application to become a collector stands. | ✓ |  |  |  |  |  |
| 🟢 | `my_security_activity` | Recent sign ins and security events on the person's account. | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| 🟢 | `search_people` | Find people on Garbigo by name, username or email. | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| 🟢 | `security_events` | Recent security events across the platform. |  |  | ✓ |  |  |  |
| 🟢 | `security_summary` | Account security overview across the platform. |  |  | ✓ |  |  |  |
| 🟠 | `add_application_note` | Add a staff only note to an application. |  |  | ✓ | ✓ | ✓ | ✓ |
| 🟠 | `admin_activate_user` | Switch an account back on. |  |  | ✓ |  |  |  |
| 🟠 | `admin_deactivate_user` | Switch an account off so the person cannot sign in. |  |  | ✓ |  |  |  |
| 🟠 | `admin_revoke_user_sessions` | Sign a person out everywhere. |  |  | ✓ |  |  |  |
| 🟠 | `admin_verify_user` | Mark an account as verified. |  |  | ✓ |  |  |  |
| 🟠 | `claim_collector_application` | Take an application to review it yourself. |  |  | ✓ | ✓ |  |  |
| 🟠 | `follow_person` | Follow a person. | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| 🟠 | `promote_applicant_to_collector` | Approve an accepted application so the person becomes a collector. |  |  | ✓ |  |  |  |
| 🟠 | `review_person` | Leave a star rating and comment for a person, such as a collector. | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| 🟠 | `set_collector_application_status` | Move an application forward, send it back for more information, or reject it. |  |  | ✓ | ✓ |  |  |
| 🟠 | `sign_out_other_sessions` | Sign the person out everywhere except this device. | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| 🟠 | `unfollow_person` | Stop following a person. | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |

## Pickups, septic service and places (collection-service)

70 abilities

| | Ability | What it does | Client | Collector | Admin | Ops | Finance | Support |
|:--:|---|---|:--:|:--:|:--:|:--:|:--:|:--:|
| 🟢 | `collector_eta` | How far away the assigned collector is and when they will arrive. | ✓ | ✓ | ✓ | ✓ |  | ✓ |
| 🟢 | `collector_performance` | How each collector is doing. |  |  | ✓ | ✓ | ✓ |  |
| 🟢 | `collector_route_today` | The collector's open jobs in the best order to visit them. |  | ✓ |  |  |  |  |
| 🟢 | `complaint_stats` | Complaint numbers by status and kind. |  |  | ✓ | ✓ | ✓ | ✓ |
| 🟢 | `find_collectors_near` | Collectors working near a point. | ✓ |  | ✓ | ✓ |  | ✓ |
| 🟢 | `find_open_pickup_jobs` | Open pickup jobs near a point that the collector can take. |  | ✓ |  |  |  |  |
| 🟢 | `find_open_septic_jobs` | Open septic jobs near a point that the collector can take. |  | ✓ |  |  |  |  |
| 🟢 | `geocode_address` | Turn an address into latitude and longitude. | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| 🟢 | `get_pickup` | Full details of one pickup. | ✓ | ✓ |  |  |  |  |
| 🟢 | `get_septic` | Full details of one septic request. | ✓ | ✓ |  |  |  |  |
| 🟢 | `list_my_complaints` | Complaints the person has filed. | ✓ | ✓ |  |  |  |  |
| 🟢 | `list_my_pickup_jobs` | Jobs assigned to the collector. |  | ✓ |  |  |  |  |
| 🟢 | `list_my_pickups` | The person's pickups, newest first, with status and price. | ✓ |  |  |  |  |  |
| 🟢 | `list_my_septic_jobs` | Jobs assigned to the collector. |  | ✓ |  |  |  |  |
| 🟢 | `list_my_septics` | The person's septic requests, newest first, with status and price. | ✓ |  |  |  |  |  |
| 🟢 | `list_repeating_pickups` | The person's repeating pickup schedules. | ✓ |  |  |  |  |  |
| 🟢 | `list_saved_places` | The person's saved places with their ids. | ✓ |  |  |  |  |  |
| 🟢 | `live_operations` | What is happening right now: active jobs and collectors on the road. |  |  | ✓ | ✓ | ✓ |  |
| 🟢 | `platform_overview` | Platform analytics for the last days: requests, revenue, collectors, trends. |  |  | ✓ | ✓ | ✓ |  |
| 🟢 | `platform_stats` | Headline request numbers. |  |  | ✓ | ✓ | ✓ |  |
| 🟢 | `requests_per_day` | How many requests came in each day. |  |  | ✓ | ✓ | ✓ |  |
| 🟢 | `revenue_stats` | Revenue numbers. |  |  | ✓ | ✓ | ✓ |  |
| 🟢 | `reverse_geocode` | Turn coordinates into an address. | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| 🟢 | `staff_get_complaint` | One complaint in full. |  |  | ✓ | ✓ | ✓ | ✓ |
| 🟢 | `staff_get_pickup` | Full details of any pickup. |  |  | ✓ | ✓ | ✓ | ✓ |
| 🟢 | `staff_get_septic` | Full details of any septic request. |  |  | ✓ | ✓ | ✓ | ✓ |
| 🟢 | `staff_get_user` | One user's details with their activity. |  |  | ✓ | ✓ | ✓ | ✓ |
| 🟢 | `staff_list_complaints` | Search all complaints. |  |  | ✓ | ✓ | ✓ | ✓ |
| 🟢 | `staff_search_pickups` | Search all pickups on the platform. |  |  | ✓ | ✓ | ✓ | ✓ |
| 🟢 | `staff_search_septics` | Search all septic requests on the platform. |  |  | ✓ | ✓ | ✓ | ✓ |
| 🟢 | `staff_search_users` | Search the users the collection service knows, by role or text. |  |  | ✓ | ✓ | ✓ | ✓ |
| 🟢 | `suggest_places` | Suggest places that match some typed text, with ids for details. | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| 🟢 | `system_health` | Health of the collection system. |  |  | ✓ | ✓ |  |  |
| 🟠 | `accept_pickup_job` | Accept a pickup job. |  | ✓ |  |  |  |  |
| 🟠 | `accept_septic_job` | Accept a septic job. |  | ✓ |  |  |  |  |
| 🟠 | `assign_collector_to_pickup` | Choose a collector for a pickup. | ✓ |  |  |  |  |  |
| 🟠 | `assign_collector_to_septic` | Choose a collector for a septic request. | ✓ |  |  |  |  |  |
| 🟠 | `cancel_pickup` | Cancel a pickup. | ✓ |  |  |  |  |  |
| 🟠 | `cancel_septic` | Cancel a septic request. | ✓ |  |  |  |  |  |
| 🟠 | `confirm_pickup_done` | Confirm that the pickup was completed properly. | ✓ |  |  |  |  |  |
| 🟠 | `confirm_septic_done` | Confirm that the septic request was completed properly. | ✓ |  |  |  |  |  |
| 🟠 | `create_repeating_pickup` | Set up a pickup that repeats. | ✓ |  |  |  |  |  |
| 🟠 | `decline_pickup_job` | Decline a pickup job. |  | ✓ |  |  |  |  |
| 🟠 | `decline_septic_job` | Decline a septic job. |  | ✓ |  |  |  |  |
| 🟠 | `delete_repeating_pickup` | Stop a repeating pickup. | ✓ |  |  |  |  |  |
| 🟠 | `delete_saved_place` | Remove a saved place. | ✓ |  |  |  |  |  |
| 🟠 | `dispute_pickup` | Say the pickup was not done properly. | ✓ |  |  |  |  |  |
| 🟠 | `dispute_septic` | Say the septic request was not done properly. | ✓ |  |  |  |  |  |
| 🟠 | `file_complaint` | File a complaint about a pickup or septic job. | ✓ | ✓ |  |  |  |  |
| 🟠 | `rate_pickup` | Rate a finished pickup from 1 to 5 stars. | ✓ |  |  |  |  |  |
| 🟠 | `rate_septic` | Rate a finished septic request from 1 to 5 stars. | ✓ |  |  |  |  |  |
| 🟠 | `request_pickup` | Book a pickup. | ✓ |  |  |  |  |  |
| 🟠 | `request_septic` | Book a septic request. | ✓ |  |  |  |  |  |
| 🟠 | `save_place` | Save a place such as Home or Office for later bookings. | ✓ |  |  |  |  |  |
| 🟠 | `set_pickup_price` | Set the price the person offers for a pickup, in US dollars. | ✓ |  |  |  |  |  |
| 🟠 | `set_septic_price` | Set the price the person offers for a septic request, in US dollars. | ✓ |  |  |  |  |  |
| 🟠 | `staff_assign_pickup` | Assign a collector to any pickup. |  |  | ✓ | ✓ |  |  |
| 🟠 | `staff_assign_septic` | Assign a collector to any septic request. |  |  | ✓ | ✓ |  |  |
| 🟠 | `staff_set_complaint_status` | Move a complaint to a new status. |  |  | ✓ | ✓ |  | ✓ |
| 🟠 | `staff_set_pickup_price` | Set the quoted price of any pickup, in US dollars. |  |  | ✓ | ✓ |  |  |
| 🟠 | `staff_set_pickup_status` | Change the status of any pickup. |  |  | ✓ | ✓ |  |  |
| 🟠 | `staff_set_septic_price` | Set the quoted price of any septic request, in US dollars. |  |  | ✓ | ✓ |  |  |
| 🟠 | `staff_set_septic_status` | Change the status of any septic request. |  |  | ✓ | ✓ |  |  |
| 🟠 | `update_pickup` | Change the time, place, waste type or notes of a pickup that has not started. | ✓ |  |  |  |  |  |
| 🟠 | `update_pickup_job_status` | Move a pickup job forward: start it or mark it done. |  | ✓ |  |  |  |  |
| 🟠 | `update_septic_job_status` | Move a septic job forward: start it or mark it done. |  | ✓ |  |  |  |  |
| 🔴 | `pay_for_pickup` | Pay for a pickup from the wallet at the agreed price. | ✓ |  |  |  |  |  |
| 🔴 | `pay_for_septic` | Pay for a septic request from the wallet at the agreed price. | ✓ |  |  |  |  |  |
| 🔴 | `staff_set_pickup_payment_status` | Change the payment status of any pickup. |  |  | ✓ |  | ✓ |  |
| 🔴 | `staff_set_septic_payment_status` | Change the payment status of any septic request. |  |  | ✓ |  | ✓ |  |

## Messages (messenger-service)

8 abilities

| | Ability | What it does | Client | Collector | Admin | Ops | Finance | Support |
|:--:|---|---|:--:|:--:|:--:|:--:|:--:|:--:|
| 🟢 | `count_unread_notifications` | How many notifications are unread. | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| 🟢 | `list_call_history` | Recent voice and video calls. | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| 🟢 | `list_chats` | The person's chats and groups with the latest message of each. | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| 🟢 | `list_notifications` | The person's notifications. | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| 🟢 | `read_chat` | Read the messages in one chat, newest page first. | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| 🔵 | `mark_notifications_read` | Mark all notifications as read. | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| 🔵 | `start_chat` | Open a private chat with a person, or find the one that already exists. | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |
| 🟠 | `send_message` | Send a text message in a chat as the person. | ✓ | ✓ | ✓ | ✓ | ✓ | ✓ |

## Wallet and money (wallet-service)

37 abilities

| | Ability | What it does | Client | Collector | Admin | Ops | Finance | Support |
|:--:|---|---|:--:|:--:|:--:|:--:|:--:|:--:|
| 🟢 | `exchange_rates_admin` | The exchange rates in use. |  |  | ✓ | ✓ | ✓ |  |
| 🟢 | `finance_balance_overview` | Total wallet balances held by currency. |  |  | ✓ | ✓ | ✓ |  |
| 🟢 | `finance_daily_report` | The money report for one day. |  |  | ✓ | ✓ | ✓ |  |
| 🟢 | `finance_deposits` | All deposits on the platform. |  |  | ✓ | ✓ | ✓ |  |
| 🟢 | `finance_disbursements` | All withdrawals on the platform. |  |  | ✓ | ✓ | ✓ |  |
| 🟢 | `finance_ledger` | The full money ledger. |  |  | ✓ | ✓ | ✓ |  |
| 🟢 | `finance_payments` | All payments for jobs. |  |  | ✓ | ✓ | ✓ |  |
| 🟢 | `finance_summary` | Money overview of the whole platform. |  |  | ✓ | ✓ | ✓ |  |
| 🟢 | `finance_transfers` | All transfers between wallets. |  |  | ✓ | ✓ | ✓ |  |
| 🟢 | `find_wallets` | Find wallets by name, email or number. |  |  | ✓ | ✓ | ✓ |  |
| 🟢 | `gateway_balances` | What each payment gateway holds. |  |  | ✓ | ✓ | ✓ |  |
| 🟢 | `get_exchange_rates` | Current currency exchange rates the wallet uses. | ✓ | ✓ |  |  |  |  |
| 🟢 | `get_user_wallet` | One user's wallet. |  |  | ✓ | ✓ | ✓ |  |
| 🟢 | `get_wallet` | The person's wallet: account number, balance, currency and linked accounts. | ✓ | ✓ |  |  |  |  |
| 🟢 | `list_deposits` | The person's deposits and whether each completed. | ✓ | ✓ |  |  |  |  |
| 🟢 | `list_transactions` | Everything that moved in the wallet, newest first. | ✓ | ✓ |  |  |  |  |
| 🟢 | `list_transfers` | Money the person sent to or received from other people. | ✓ | ✓ |  |  |  |  |
| 🟢 | `list_withdrawals` | The person's withdrawals and whether each completed. | ✓ | ✓ |  |  |  |  |
| 🟢 | `pending_reconciliation` | Deposits and withdrawals waiting for a decision. |  |  | ✓ | ✓ | ✓ |  |
| 🟢 | `wallet_statement` | A statement of wallet activity between two dates. | ✓ | ✓ |  |  |  |  |
| 🟢 | `wallet_transactions_all` | Every wallet transaction on the platform. |  |  | ✓ | ✓ | ✓ |  |
| 🔵 | `check_payment_status` | Ask the payment gateway what happened to a deposit or withdrawal that still shows as waiting, and settle it. | ✓ | ✓ |  |  |  |  |
| 🔵 | `freeze_my_wallet` | Freeze the wallet so nothing can leave it. | ✓ | ✓ |  |  |  |  |
| 🟠 | `cancel_pending_deposit` | Cancel a deposit that is still waiting and was not paid. | ✓ | ✓ |  |  |  |  |
| 🟠 | `freeze_user_wallet` | Freeze a person's wallet. |  |  | ✓ |  | ✓ |  |
| 🟠 | `save_mpesa_phone` | Save the Safaricom number used for M-Pesa deposits and withdrawals. | ✓ | ✓ |  |  |  |  |
| 🟠 | `save_paypal_email` | Save the PayPal email used for withdrawals. | ✓ | ✓ |  |  |  |  |
| 🟠 | `set_preferred_currency` | Choose which currency the wallet shows amounts in. | ✓ | ✓ |  |  |  |  |
| 🟠 | `unfreeze_my_wallet` | Unfreeze the wallet. | ✓ | ✓ |  |  |  |  |
| 🟠 | `unfreeze_user_wallet` | Unfreeze a person's wallet. |  |  | ✓ |  | ✓ |  |
| 🔴 | `approve_deposit` | Approve a deposit waiting in reconciliation, which credits the wallet. |  |  | ✓ |  | ✓ |  |
| 🔴 | `approve_withdrawal` | Approve a withdrawal waiting in reconciliation, which pays it out. |  |  | ✓ |  | ✓ |  |
| 🔴 | `deposit_funds` | Add money to the wallet. | ✓ | ✓ |  |  |  |  |
| 🔴 | `reject_deposit` | Reject a deposit waiting in reconciliation. |  |  | ✓ |  | ✓ |  |
| 🔴 | `reject_withdrawal` | Reject a withdrawal waiting in reconciliation. |  |  | ✓ |  | ✓ |  |
| 🔴 | `transfer_money` | Send money from the wallet to another Garbigo user. | ✓ | ✓ |  |  |  |  |
| 🔴 | `withdraw_funds` | Take money out of the wallet to M-Pesa, PayPal, a card account or another payout method. | ✓ | ✓ |  |  |  |  |
