# Everything the assistant can do

The catalog has **146 abilities**. Each one is a fixed call to one Garbigo endpoint, limited to the roles ticked below. Six more tools are built into the assistant itself and are listed at the end of this page. The assistant cannot call anything that is not on this page.

| Risk | Meaning |
|:--:|---|
| Read | **Reads.** Runs at once. Only looks things up. |
| Auto | **Runs at once.** A small change that is easy to undo, such as opening a chat. |
| Ask | **Asks first.** Changes real data, so a confirmation card must be accepted. |
| Money | **Asks first and needs a tick.** Moves money. Confirm plus an acknowledgement. |

The source of truth is `ToolCatalog.java`. When you add a tool there, add its row here too.

## In the app

1 ability

| Risk | Ability | What it does | Client | Collector | Admin | Ops | Finance | Support |
|:--:|---|---|:--:|:--:|:--:|:--:|:--:|:--:|
| Read | `open_screen` | Open a screen of the Garbigo app for the person, for example the wallet or the messenger. | Yes | Yes | Yes | Yes | Yes | Yes |

## Accounts and people (auth-service)

30 abilities

| Risk | Ability | What it does | Client | Collector | Admin | Ops | Finance | Support |
|:--:|---|---|:--:|:--:|:--:|:--:|:--:|:--:|
| Read | `admin_list_users` | List accounts with filters. |  |  | Yes |  |  |  |
| Read | `admin_user_overview` | User counts by role and state. |  |  | Yes |  |  |  |
| Read | `collector_application_stats` | How many applications are in each state. |  |  | Yes | Yes | Yes | Yes |
| Read | `get_collector_application` | One application in full. |  |  | Yes | Yes | Yes | Yes |
| Read | `get_my_profile` | The signed in person's own profile: name, role, contact details, verification. | Yes | Yes | Yes | Yes | Yes | Yes |
| Read | `get_person` | A person's public profile with followers, likes and rating. | Yes | Yes | Yes | Yes | Yes | Yes |
| Read | `get_reviews` | Reviews written about a person. | Yes | Yes | Yes | Yes | Yes | Yes |
| Read | `list_collector_applications` | Applications from people who want to become collectors. |  |  | Yes | Yes | Yes | Yes |
| Read | `list_collectors` | Find collectors, for example to choose one for a job. | Yes | Yes | Yes | Yes | Yes | Yes |
| Read | `list_my_devices` | Devices the person has used to sign in, and which ones are trusted. | Yes | Yes | Yes | Yes | Yes | Yes |
| Read | `list_my_followers` | The people who follow the signed in person. | Yes | Yes | Yes | Yes | Yes | Yes |
| Read | `list_my_sessions` | Places the person is signed in right now. | Yes | Yes | Yes | Yes | Yes | Yes |
| Read | `list_people_i_follow` | The people the signed in person follows. | Yes | Yes | Yes | Yes | Yes | Yes |
| Read | `my_collector_application` | Where the person's application to become a collector stands. | Yes |  |  |  |  |  |
| Read | `my_security_activity` | Recent sign ins and security events on the person's account. | Yes | Yes | Yes | Yes | Yes | Yes |
| Read | `search_people` | Find people on Garbigo by name, username or email. | Yes | Yes | Yes | Yes | Yes | Yes |
| Read | `security_events` | Recent security events across the platform. |  |  | Yes |  |  |  |
| Read | `security_summary` | Account security overview across the platform. |  |  | Yes |  |  |  |
| Ask | `add_application_note` | Add a staff only note to an application. |  |  | Yes | Yes | Yes | Yes |
| Ask | `admin_activate_user` | Switch an account back on. |  |  | Yes |  |  |  |
| Ask | `admin_deactivate_user` | Switch an account off so the person cannot sign in. |  |  | Yes |  |  |  |
| Ask | `admin_revoke_user_sessions` | Sign a person out everywhere. |  |  | Yes |  |  |  |
| Ask | `admin_verify_user` | Mark an account as verified. |  |  | Yes |  |  |  |
| Ask | `claim_collector_application` | Take an application to review it yourself. |  |  | Yes | Yes |  |  |
| Ask | `follow_person` | Follow a person. | Yes | Yes | Yes | Yes | Yes | Yes |
| Ask | `promote_applicant_to_collector` | Approve an accepted application so the person becomes a collector. |  |  | Yes |  |  |  |
| Ask | `review_person` | Leave a star rating and comment for a person, such as a collector. | Yes | Yes | Yes | Yes | Yes | Yes |
| Ask | `set_collector_application_status` | Move an application forward, send it back for more information, or reject it. |  |  | Yes | Yes |  |  |
| Ask | `sign_out_other_sessions` | Sign the person out everywhere except this device. | Yes | Yes | Yes | Yes | Yes | Yes |
| Ask | `unfollow_person` | Stop following a person. | Yes | Yes | Yes | Yes | Yes | Yes |

## Pickups, septic service and places (collection-service)

70 abilities

| Risk | Ability | What it does | Client | Collector | Admin | Ops | Finance | Support |
|:--:|---|---|:--:|:--:|:--:|:--:|:--:|:--:|
| Read | `collector_eta` | How far away the assigned collector is and when they will arrive. | Yes | Yes | Yes | Yes |  | Yes |
| Read | `collector_performance` | How each collector is doing. |  |  | Yes | Yes | Yes |  |
| Read | `collector_route_today` | The collector's open jobs in the best order to visit them. |  | Yes |  |  |  |  |
| Read | `complaint_stats` | Complaint numbers by status and kind. |  |  | Yes | Yes | Yes | Yes |
| Read | `find_collectors_near` | Collectors working near a point. | Yes |  | Yes | Yes |  | Yes |
| Read | `find_open_pickup_jobs` | Open pickup jobs near a point that the collector can take. |  | Yes |  |  |  |  |
| Read | `find_open_septic_jobs` | Open septic jobs near a point that the collector can take. |  | Yes |  |  |  |  |
| Read | `geocode_address` | Turn an address into latitude and longitude. | Yes | Yes | Yes | Yes | Yes | Yes |
| Read | `get_pickup` | Full details of one pickup. | Yes | Yes |  |  |  |  |
| Read | `get_septic` | Full details of one septic request. | Yes | Yes |  |  |  |  |
| Read | `list_my_complaints` | Complaints the person has filed. | Yes | Yes |  |  |  |  |
| Read | `list_my_pickup_jobs` | Jobs assigned to the collector. |  | Yes |  |  |  |  |
| Read | `list_my_pickups` | The person's pickups, newest first, with status and price. | Yes |  |  |  |  |  |
| Read | `list_my_septic_jobs` | Jobs assigned to the collector. |  | Yes |  |  |  |  |
| Read | `list_my_septics` | The person's septic requests, newest first, with status and price. | Yes |  |  |  |  |  |
| Read | `list_repeating_pickups` | The person's repeating pickup schedules. | Yes |  |  |  |  |  |
| Read | `list_saved_places` | The person's saved places with their ids. | Yes |  |  |  |  |  |
| Read | `live_operations` | What is happening right now: active jobs and collectors on the road. |  |  | Yes | Yes | Yes |  |
| Read | `platform_overview` | Platform analytics for the last days: requests, revenue, collectors, trends. |  |  | Yes | Yes | Yes |  |
| Read | `platform_stats` | Headline request numbers. |  |  | Yes | Yes | Yes |  |
| Read | `requests_per_day` | How many requests came in each day. |  |  | Yes | Yes | Yes |  |
| Read | `revenue_stats` | Revenue numbers. |  |  | Yes | Yes | Yes |  |
| Read | `reverse_geocode` | Turn coordinates into an address. | Yes | Yes | Yes | Yes | Yes | Yes |
| Read | `staff_get_complaint` | One complaint in full. |  |  | Yes | Yes | Yes | Yes |
| Read | `staff_get_pickup` | Full details of any pickup. |  |  | Yes | Yes | Yes | Yes |
| Read | `staff_get_septic` | Full details of any septic request. |  |  | Yes | Yes | Yes | Yes |
| Read | `staff_get_user` | One user's details with their activity. |  |  | Yes | Yes | Yes | Yes |
| Read | `staff_list_complaints` | Search all complaints. |  |  | Yes | Yes | Yes | Yes |
| Read | `staff_search_pickups` | Search all pickups on the platform. |  |  | Yes | Yes | Yes | Yes |
| Read | `staff_search_septics` | Search all septic requests on the platform. |  |  | Yes | Yes | Yes | Yes |
| Read | `staff_search_users` | Search the users the collection service knows, by role or text. |  |  | Yes | Yes | Yes | Yes |
| Read | `suggest_places` | Suggest places that match some typed text, with ids for details. | Yes | Yes | Yes | Yes | Yes | Yes |
| Read | `system_health` | Health of the collection system. |  |  | Yes | Yes |  |  |
| Ask | `accept_pickup_job` | Accept a pickup job. |  | Yes |  |  |  |  |
| Ask | `accept_septic_job` | Accept a septic job. |  | Yes |  |  |  |  |
| Ask | `assign_collector_to_pickup` | Choose a collector for a pickup. | Yes |  |  |  |  |  |
| Ask | `assign_collector_to_septic` | Choose a collector for a septic request. | Yes |  |  |  |  |  |
| Ask | `cancel_pickup` | Cancel a pickup. | Yes |  |  |  |  |  |
| Ask | `cancel_septic` | Cancel a septic request. | Yes |  |  |  |  |  |
| Ask | `confirm_pickup_done` | Confirm that the pickup was completed properly. | Yes |  |  |  |  |  |
| Ask | `confirm_septic_done` | Confirm that the septic request was completed properly. | Yes |  |  |  |  |  |
| Ask | `create_repeating_pickup` | Set up a pickup that repeats. | Yes |  |  |  |  |  |
| Ask | `decline_pickup_job` | Decline a pickup job. |  | Yes |  |  |  |  |
| Ask | `decline_septic_job` | Decline a septic job. |  | Yes |  |  |  |  |
| Ask | `delete_repeating_pickup` | Stop a repeating pickup. | Yes |  |  |  |  |  |
| Ask | `delete_saved_place` | Remove a saved place. | Yes |  |  |  |  |  |
| Ask | `dispute_pickup` | Say the pickup was not done properly. | Yes |  |  |  |  |  |
| Ask | `dispute_septic` | Say the septic request was not done properly. | Yes |  |  |  |  |  |
| Ask | `file_complaint` | File a complaint about a pickup or septic job. | Yes | Yes |  |  |  |  |
| Ask | `rate_pickup` | Rate a finished pickup from 1 to 5 stars. | Yes |  |  |  |  |  |
| Ask | `rate_septic` | Rate a finished septic request from 1 to 5 stars. | Yes |  |  |  |  |  |
| Ask | `request_pickup` | Book a pickup. | Yes |  |  |  |  |  |
| Ask | `request_septic` | Book a septic request. | Yes |  |  |  |  |  |
| Ask | `save_place` | Save a place such as Home or Office for later bookings. | Yes |  |  |  |  |  |
| Ask | `set_pickup_price` | Set the price the person offers for a pickup, in US dollars. | Yes |  |  |  |  |  |
| Ask | `set_septic_price` | Set the price the person offers for a septic request, in US dollars. | Yes |  |  |  |  |  |
| Ask | `staff_assign_pickup` | Assign a collector to any pickup. |  |  | Yes | Yes |  |  |
| Ask | `staff_assign_septic` | Assign a collector to any septic request. |  |  | Yes | Yes |  |  |
| Ask | `staff_set_complaint_status` | Move a complaint to a new status. |  |  | Yes | Yes |  | Yes |
| Ask | `staff_set_pickup_price` | Set the quoted price of any pickup, in US dollars. |  |  | Yes | Yes |  |  |
| Ask | `staff_set_pickup_status` | Change the status of any pickup. |  |  | Yes | Yes |  |  |
| Ask | `staff_set_septic_price` | Set the quoted price of any septic request, in US dollars. |  |  | Yes | Yes |  |  |
| Ask | `staff_set_septic_status` | Change the status of any septic request. |  |  | Yes | Yes |  |  |
| Ask | `update_pickup` | Change the time, place, waste type or notes of a pickup that has not started. | Yes |  |  |  |  |  |
| Ask | `update_pickup_job_status` | Move a pickup job forward: start it or mark it done. |  | Yes |  |  |  |  |
| Ask | `update_septic_job_status` | Move a septic job forward: start it or mark it done. |  | Yes |  |  |  |  |
| Money | `pay_for_pickup` | Pay for a pickup from the wallet at the agreed price. | Yes |  |  |  |  |  |
| Money | `pay_for_septic` | Pay for a septic request from the wallet at the agreed price. | Yes |  |  |  |  |  |
| Money | `staff_set_pickup_payment_status` | Change the payment status of any pickup. |  |  | Yes |  | Yes |  |
| Money | `staff_set_septic_payment_status` | Change the payment status of any septic request. |  |  | Yes |  | Yes |  |

## Messages (messenger-service)

8 abilities

| Risk | Ability | What it does | Client | Collector | Admin | Ops | Finance | Support |
|:--:|---|---|:--:|:--:|:--:|:--:|:--:|:--:|
| Read | `count_unread_notifications` | How many notifications are unread. | Yes | Yes | Yes | Yes | Yes | Yes |
| Read | `list_call_history` | Recent voice and video calls. | Yes | Yes | Yes | Yes | Yes | Yes |
| Read | `list_chats` | The person's chats and groups with the latest message of each. | Yes | Yes | Yes | Yes | Yes | Yes |
| Read | `list_notifications` | The person's notifications. | Yes | Yes | Yes | Yes | Yes | Yes |
| Read | `read_chat` | Read the messages in one chat, newest page first. | Yes | Yes | Yes | Yes | Yes | Yes |
| Auto | `mark_notifications_read` | Mark all notifications as read. | Yes | Yes | Yes | Yes | Yes | Yes |
| Auto | `start_chat` | Open a private chat with a person, or find the one that already exists. | Yes | Yes | Yes | Yes | Yes | Yes |
| Ask | `send_message` | Send a text message in a chat as the person. | Yes | Yes | Yes | Yes | Yes | Yes |

## Wallet and money (wallet-service)

37 abilities

| Risk | Ability | What it does | Client | Collector | Admin | Ops | Finance | Support |
|:--:|---|---|:--:|:--:|:--:|:--:|:--:|:--:|
| Read | `exchange_rates_admin` | The exchange rates in use. |  |  | Yes | Yes | Yes |  |
| Read | `finance_balance_overview` | Total wallet balances held by currency. |  |  | Yes | Yes | Yes |  |
| Read | `finance_daily_report` | The money report for one day. |  |  | Yes | Yes | Yes |  |
| Read | `finance_deposits` | All deposits on the platform. |  |  | Yes | Yes | Yes |  |
| Read | `finance_disbursements` | All withdrawals on the platform. |  |  | Yes | Yes | Yes |  |
| Read | `finance_ledger` | The full money ledger. |  |  | Yes | Yes | Yes |  |
| Read | `finance_payments` | All payments for jobs. |  |  | Yes | Yes | Yes |  |
| Read | `finance_summary` | Money overview of the whole platform. |  |  | Yes | Yes | Yes |  |
| Read | `finance_transfers` | All transfers between wallets. |  |  | Yes | Yes | Yes |  |
| Read | `find_wallets` | Find wallets by name, email or number. |  |  | Yes | Yes | Yes |  |
| Read | `gateway_balances` | What each payment gateway holds. |  |  | Yes | Yes | Yes |  |
| Read | `get_exchange_rates` | Current currency exchange rates the wallet uses. | Yes | Yes |  |  |  |  |
| Read | `get_user_wallet` | One user's wallet. |  |  | Yes | Yes | Yes |  |
| Read | `get_wallet` | The person's wallet: account number, balance, currency and linked accounts. | Yes | Yes |  |  |  |  |
| Read | `list_deposits` | The person's deposits and whether each completed. | Yes | Yes |  |  |  |  |
| Read | `list_transactions` | Everything that moved in the wallet, newest first. | Yes | Yes |  |  |  |  |
| Read | `list_transfers` | Money the person sent to or received from other people. | Yes | Yes |  |  |  |  |
| Read | `list_withdrawals` | The person's withdrawals and whether each completed. | Yes | Yes |  |  |  |  |
| Read | `pending_reconciliation` | Deposits and withdrawals waiting for a decision. |  |  | Yes | Yes | Yes |  |
| Read | `wallet_statement` | A statement of wallet activity between two dates. | Yes | Yes |  |  |  |  |
| Read | `wallet_transactions_all` | Every wallet transaction on the platform. |  |  | Yes | Yes | Yes |  |
| Auto | `check_payment_status` | Ask the payment gateway what happened to a deposit or withdrawal that still shows as waiting, and settle it. | Yes | Yes |  |  |  |  |
| Auto | `freeze_my_wallet` | Freeze the wallet so nothing can leave it. | Yes | Yes |  |  |  |  |
| Ask | `cancel_pending_deposit` | Cancel a deposit that is still waiting and was not paid. | Yes | Yes |  |  |  |  |
| Ask | `freeze_user_wallet` | Freeze a person's wallet. |  |  | Yes |  | Yes |  |
| Ask | `save_mpesa_phone` | Save the Safaricom number used for M-Pesa deposits and withdrawals. | Yes | Yes |  |  |  |  |
| Ask | `save_paypal_email` | Save the PayPal email used for withdrawals. | Yes | Yes |  |  |  |  |
| Ask | `set_preferred_currency` | Choose which currency the wallet shows amounts in. | Yes | Yes |  |  |  |  |
| Ask | `unfreeze_my_wallet` | Unfreeze the wallet. | Yes | Yes |  |  |  |  |
| Ask | `unfreeze_user_wallet` | Unfreeze a person's wallet. |  |  | Yes |  | Yes |  |
| Money | `approve_deposit` | Approve a deposit waiting in reconciliation, which credits the wallet. |  |  | Yes |  | Yes |  |
| Money | `approve_withdrawal` | Approve a withdrawal waiting in reconciliation, which pays it out. |  |  | Yes |  | Yes |  |
| Money | `deposit_funds` | Add money to the wallet. | Yes | Yes |  |  |  |  |
| Money | `reject_deposit` | Reject a deposit waiting in reconciliation. |  |  | Yes |  | Yes |  |
| Money | `reject_withdrawal` | Reject a withdrawal waiting in reconciliation. |  |  | Yes |  | Yes |  |
| Money | `transfer_money` | Send money from the wallet to another Garbigo user. | Yes | Yes |  |  |  |  |
| Money | `withdraw_funds` | Take money out of the wallet to M-Pesa, PayPal, a card account or another payout method. | Yes | Yes |  |  |  |  |

## The assistant's own tools

Six more tools are built into the assistant and are not calls to another service. They are written in
`AssistantTools.java` and run inside this service.

| Risk | Ability | What it does | Client | Collector | Admin | Ops | Finance | Support |
|:--:|---|---|:--:|:--:|:--:|:--:|:--:|:--:|
| Auto | `create_document` | Make a document (report, letter, table, charts) in a chosen design. The person downloads it from the chat as PDF, Word, Excel, CSV, HTML, Markdown, text, JSON, SVG, PNG or JPG. | Yes | Yes | Yes | Yes | Yes | Yes |
| Auto | `restyle_document` | Change the design of a document made earlier without touching its content. | Yes | Yes | Yes | Yes | Yes | Yes |
| Read | `list_documents` | List the documents made for the person. | Yes | Yes | Yes | Yes | Yes | Yes |
| Ask | `send_email` | Send an email with documents attached. The card shows the recipients, subject and message first. | Yes | Yes | Yes | Yes | Yes | Yes |
| Read | `get_my_ai_settings` | Read the person's own assistant settings. | Yes | Yes | Yes | Yes | Yes | Yes |
| Auto | `update_my_ai_settings` | Change the person's own assistant settings, for example the document design. | Yes | Yes | Yes | Yes | Yes | Yes |

The table shows who has each tool by default. An administrator can narrow it in the AI settings: `access.documentRoles`,
`email.roles`, `email.externalRoles` and `access.disabledTools`. `send_email` only exists when the mail account is set up.
