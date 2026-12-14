package com.garbigo.ai.tools;

import static com.garbigo.ai.tools.ToolBuilder.tool;

import com.garbigo.ai.constant.Roles;
import com.garbigo.ai.enums.Risk;
import com.garbigo.ai.enums.Target;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Every tool the assistant can use, written out in one place so it can be read and reviewed like a permission list.
 *
 * What is NOT here on purpose: deleting accounts, manual wallet credits and debits, business payments, M-Pesa
 * reversals, changing service settings, and anything that changes a password or signs in for someone. Those stay in
 * the screens built for them, where a person sees every detail before acting.
 */
public final class ToolCatalog {

    private static final String[] WASTE = {"GENERAL", "ORGANIC", "RECYCLABLE", "HAZARDOUS", "ELECTRONIC", "BULK"};
    private static final String[] STATUS = {"PENDING", "ASSIGNED", "ACCEPTED", "IN_PROGRESS", "COMPLETED", "CANCELLED", "DISPUTED"};
    private static final String[] PAY_STATUS = {"UNPAID", "PENDING", "PAID", "FAILED", "REFUNDED"};
    private static final String[] DAYS = {"MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY"};
    private static final String[] APP_STATUS = {"SUBMITTED", "PROCESSING", "MORE_INFO_NEEDED", "VERIFIED", "ACCEPTED", "REJECTED"};
    private static final String[] SCREENS = {
            "home", "pickups", "septic", "collectors", "schedules", "places", "complaints", "messenger", "maps",
            "wallet", "explore", "profile", "appearance", "jobs", "route", "requests", "users", "applications",
            "finance", "security", "system", "reports", "documents"};
    private static final String TIME_HELP = "An ISO-8601 time in UTC such as 2026-12-14T06:00:00Z. Work it out from the current time in the system prompt.";

    private static final Set<String> STAFF = Roles.STAFF;
    private static final Set<String> MONEY_STAFF = Set.of(Roles.ADMIN, Roles.FINANCE);
    private static final Set<String> OPS_STAFF = Set.of(Roles.ADMIN, Roles.OPERATIONS);
    private static final Set<String> SEE_OPS = Set.of(Roles.ADMIN, Roles.OPERATIONS, Roles.FINANCE);

    private ToolCatalog() {
    }

    private static Schema location() {
        return Schema.obj()
                .str("locationName", "A short name such as Home or Office", true)
                .str("address", "Street address", true)
                .str("landmark", "A landmark that helps the collector find it", false)
                .str("city", "City or town", false)
                .num("latitude", "Latitude. Use geocode_address if the person gave only an address", true)
                .num("longitude", "Longitude. Use geocode_address if the person gave only an address", true);
    }

    public static List<ToolSpec> all() {
        List<ToolSpec> out = new ArrayList<>();
        screens(out);
        account(out);
        social(out);
        messenger(out);
        maps(out);
        wallet(out);
        for (boolean septic : new boolean[]{false, true}) {
            clientRequests(out, septic);
            collectorJobs(out, septic);
            staffRequests(out, septic);
        }
        placesAndSchedules(out);
        complaints(out);
        staffDashboards(out);
        staffPeople(out);
        staffFinance(out);
        out.addAll(AssistantTools.all());
        return out;
    }

    // screens

    private static void screens(List<ToolSpec> out) {
        out.add(tool("open_screen")
                .about("Open a screen of the Garbigo app for the person, for example the wallet or the messenger. Use it "
                        + "when the person asks to go somewhere, or after finishing a task whose details are best seen on a screen. "
                        + "If their role has no such screen the app will say so.")
                .roles(Roles.ALL).risk(Risk.READ)
                .args(Schema.obj().str("screen", "Which screen", true, SCREENS))
                .build());
    }

    // account and security

    private static void account(List<ToolSpec> out) {
        out.add(tool("get_my_profile").about("The signed in person's own profile: name, role, contact details, verification.")
                .get(Target.AUTH, "/users/profile").build());
        out.add(tool("list_my_sessions").about("Places the person is signed in right now.")
                .get(Target.AUTH, "/security/sessions").build());
        out.add(tool("list_my_devices").about("Devices the person has used to sign in, and which ones are trusted.")
                .get(Target.AUTH, "/security/devices").build());
        out.add(tool("my_security_activity").about("Recent sign ins and security events on the person's account.")
                .get(Target.AUTH, "/security/activity").build());
        out.add(tool("sign_out_other_sessions")
                .about("Sign the person out everywhere except this device. Use it when they think someone else has their account.")
                .risk(Risk.WRITE).post(Target.AUTH, "/security/sessions/revoke-others")
                .summary(a -> "Sign you out on every other device and browser").build());
    }

    // people

    private static void social(List<ToolSpec> out) {
        out.add(tool("search_people").about("Find people on Garbigo by name, username or email. Use it to get a person's id before anything else.")
                .get(Target.AUTH, "/directory/search")
                .args(Schema.obj().str("query", "At least two characters of the name, username or email", true)).build());
        out.add(tool("get_person").about("A person's public profile with followers, likes and rating.")
                .get(Target.AUTH, "/social/profile/{userId}")
                .args(Schema.obj().str("userId", "The person's id from search_people", true)).build());
        out.add(tool("list_collectors").about("Find collectors, for example to choose one for a job.")
                .get(Target.AUTH, "/users/collectors")
                .args(Schema.obj().str("search", "Part of a name", false)
                        .bool("verified", "Only verified collectors", false)
                        .bool("active", "Only active collectors", false)).build());
        out.add(tool("list_people_i_follow").about("The people the signed in person follows.")
                .get(Target.AUTH, "/directory/me/following").build());
        out.add(tool("list_my_followers").about("The people who follow the signed in person.")
                .get(Target.AUTH, "/directory/me/followers").build());
        out.add(tool("get_reviews").about("Reviews written about a person.")
                .get(Target.AUTH, "/social/reviews/{targetId}")
                .args(Schema.obj().str("targetId", "The person's id", true)).build());
        out.add(tool("follow_person").about("Follow a person.").risk(Risk.WRITE)
                .post(Target.AUTH, "/social/follow/{userId}")
                .args(Schema.obj().str("userId", "The person's id", true))
                .summary(a -> "Follow this person (id " + a.get("userId") + ")").build());
        out.add(tool("unfollow_person").about("Stop following a person.").risk(Risk.WRITE)
                .delete(Target.AUTH, "/social/follow/{userId}")
                .args(Schema.obj().str("userId", "The person's id", true))
                .summary(a -> "Stop following this person (id " + a.get("userId") + ")").build());
        out.add(tool("review_person").about("Leave a star rating and comment for a person, such as a collector.").risk(Risk.WRITE)
                .post(Target.AUTH, "/social/review")
                .args(Schema.obj().str("targetId", "The person's id", true)
                        .integer("rating", "Stars from 1 to 5", true, 1, 5)
                        .str("comment", "What to say", false))
                .summary(a -> "Review this person with " + a.get("rating") + " stars"
                        + (a.get("comment") == null ? "" : ": \"" + a.get("comment") + "\"")).build());
        out.add(tool("my_collector_application").about("Where the person's application to become a collector stands.")
                .roles(Roles.CLIENT).get(Target.AUTH, "/collector-applications/me").build());
    }

    // messenger

    private static void messenger(List<ToolSpec> out) {
        out.add(tool("list_chats").about("The person's chats and groups with the latest message of each.")
                .get(Target.MESSENGER, "/api/chats").build());
        out.add(tool("read_chat").about("Read the messages in one chat, newest page first.")
                .get(Target.MESSENGER, "/api/messages/chat/{chatId}")
                .args(Schema.obj().str("chatId", "The chat id from list_chats", true)
                        .integer("page", "Page number starting at 0", false, 0, 100)
                        .integer("size", "Messages per page, up to 30", false, 1, 30)).build());
        out.add(tool("start_chat").about("Open a private chat with a person, or find the one that already exists. Gives back the chat id.")
                .risk(Risk.SAFE_WRITE).post(Target.MESSENGER, "/api/chats/private")
                .args(Schema.obj().str("otherUserId", "The other person's id from search_people", true)).build());
        out.add(tool("send_message").about("Send a text message in a chat as the person.").risk(Risk.WRITE)
                .post(Target.MESSENGER, "/api/messages")
                .args(Schema.obj().str("chatId", "The chat id", true).str("content", "The message text", true))
                .summary(a -> "Send this message: \"" + a.get("content") + "\"").build());
        out.add(tool("list_notifications").about("The person's notifications.")
                .get(Target.MESSENGER, "/api/notifications").build());
        out.add(tool("count_unread_notifications").about("How many notifications are unread.")
                .get(Target.MESSENGER, "/api/notifications/unread-count").build());
        out.add(tool("mark_notifications_read").about("Mark all notifications as read.").risk(Risk.SAFE_WRITE)
                .post(Target.MESSENGER, "/api/notifications/read-all").build());
        out.add(tool("list_call_history").about("Recent voice and video calls.")
                .get(Target.MESSENGER, "/api/calls").build());
    }

    // maps

    private static void maps(List<ToolSpec> out) {
        out.add(tool("geocode_address").about("Turn an address into latitude and longitude.")
                .get(Target.COLLECTION, "/api/v1/maps/geocode")
                .args(Schema.obj().str("address", "The address in words", true)).build());
        out.add(tool("suggest_places").about("Suggest places that match some typed text, with ids for details.")
                .get(Target.COLLECTION, "/api/v1/maps/places/suggest")
                .args(Schema.obj().str("q", "Text to match", true)
                        .num("lat", "Latitude to search near", false)
                        .num("lng", "Longitude to search near", false)).build());
        out.add(tool("reverse_geocode").about("Turn coordinates into an address.")
                .get(Target.COLLECTION, "/api/v1/maps/geocode/reverse")
                .args(Schema.obj().num("lat", "Latitude", true).num("lng", "Longitude", true)).build());
        out.add(tool("collector_eta").about("How far away the assigned collector is and when they will arrive.")
                .roles(Roles.CLIENT, Roles.COLLECTOR, Roles.OPERATIONS, Roles.ADMIN, Roles.SUPPORT)
                .get(Target.COLLECTION, "/api/v1/maps/collections/{id}/eta")
                .args(Schema.obj().str("id", "The pickup request id", true)).build());
        out.add(tool("collector_route_today").about("The collector's open jobs in the best order to visit them.")
                .roles(Roles.COLLECTOR).get(Target.COLLECTION, "/api/v1/maps/collector/route")
                .args(Schema.obj().num("fromLat", "Where the collector is now, latitude", true)
                        .num("fromLng", "Where the collector is now, longitude", true)
                        .bool("returnToStart", "Plan the trip back to the start", false)).build());
    }

    // wallet

    private static void wallet(List<ToolSpec> out) {
        Set<String> r = Roles.FIELD;
        out.add(tool("get_wallet").about("The person's wallet: account number, balance, currency and linked accounts.")
                .roles(r).get(Target.WALLET, "/wallet").build());
        out.add(tool("get_exchange_rates").about("Current currency exchange rates the wallet uses.")
                .roles(r).get(Target.WALLET, "/wallet/rates").build());
        out.add(tool("list_transactions").about("Everything that moved in the wallet, newest first.")
                .roles(r).get(Target.WALLET, "/transactions/history").build());
        out.add(tool("list_deposits").about("The person's deposits and whether each completed.")
                .roles(r).get(Target.WALLET, "/deposits/history").build());
        out.add(tool("list_withdrawals").about("The person's withdrawals and whether each completed.")
                .roles(r).get(Target.WALLET, "/disbursements/history").build());
        out.add(tool("list_transfers").about("Money the person sent to or received from other people.")
                .roles(r).get(Target.WALLET, "/wallet/transfer/history").build());
        out.add(tool("wallet_statement").about("A statement of wallet activity between two dates.")
                .roles(r).post(Target.WALLET, "/wallet/statement")
                .args(Schema.obj().str("fromDate", "Start date as YYYY-MM-DD", true)
                        .str("toDate", "End date as YYYY-MM-DD", false)
                        .str("type", "Filter by type, leave out for everything", false)).build());
        out.add(tool("check_payment_status")
                .about("Ask the payment gateway what happened to a deposit or withdrawal that still shows as waiting, and settle it. "
                        + "This is the same as the Check button in the wallet.")
                .roles(r).risk(Risk.SAFE_WRITE).post(Target.WALLET, "/wallet/reconcile/{kind}/{id}")
                .args(Schema.obj().str("kind", "deposit or withdrawal", true, "deposit", "withdrawal")
                        .str("id", "The deposit or withdrawal id from the history", true)).build());
        out.add(tool("cancel_pending_deposit").about("Cancel a deposit that is still waiting and was not paid.")
                .roles(r).risk(Risk.WRITE).post(Target.WALLET, "/wallet/reconcile/deposit/{id}/cancel")
                .args(Schema.obj().str("id", "The deposit id", true))
                .summary(a -> "Cancel the waiting deposit " + a.get("id")).build());

        out.add(tool("deposit_funds")
                .about("Add money to the wallet. For M-Pesa the amount is in Kenyan shillings and an STK prompt goes to the phone. "
                        + "Other methods give back a secure payment link that the person must open themselves. Amounts for other "
                        + "methods are in US dollars unless a currency is given.")
                .roles(r).risk(Risk.MONEY).post(Target.WALLET, "/wallet/deposit")
                .args(Schema.obj().positive("amount", "How much to add", true)
                        .str("provider", "How to pay", true, "MPESA", "STRIPE", "PAYPAL", "FLUTTERWAVE", "NOWPAYMENTS")
                        .str("phoneNumber", "For MPESA, the Safaricom number such as 0712345678. Leave out to use the saved one", false)
                        .str("currency", "Currency code such as KES or USD. Leave out for the method's default", false))
                .summary(a -> "Add " + a.get("amount") + " " + a.getOrDefault("currency", "") + " to your wallet with "
                        + a.get("provider") + (a.get("phoneNumber") == null ? "" : " from " + a.get("phoneNumber"))).build());
        out.add(tool("transfer_money").about("Send money from the wallet to another Garbigo user. Transfers are always in US dollars, so if the person gives another currency, tell them the dollar amount and check before preparing it.")
                .roles(r).risk(Risk.MONEY).post(Target.WALLET, "/wallet/transfer")
                .args(Schema.obj().positive("amount", "How much to send, in US dollars (the currency the wallet holds and transfers move in)", true)
                        .str("recipientEmail", "The recipient's email, which is their wallet account number", true)
                        .str("description", "What it is for", false))
                .body(a -> {
                    Map<String, Object> body = new java.util.LinkedHashMap<>();
                    body.put("amount", a.get("amount"));
                    body.put("recipientAccountNumber", a.get("recipientEmail"));
                    if (a.get("description") != null) {
                        body.put("description", a.get("description"));
                    }
                    return body;
                })
                .summary(a -> "Send USD " + a.get("amount") + " from your wallet to " + a.get("recipientEmail")
                        + (a.get("description") == null ? "" : " for \"" + a.get("description") + "\"")).build());
        out.add(tool("withdraw_funds").about("Take money out of the wallet to M-Pesa, PayPal, a card account or another payout method.")
                .roles(r).risk(Risk.MONEY).post(Target.WALLET, "/disbursements")
                .args(Schema.obj().positive("amount", "How much to withdraw", true)
                        .str("provider", "Where to send it", true, "MPESA", "PAYPAL", "STRIPE")
                        .str("destination", "For MPESA the phone number, for PAYPAL the PayPal email. Leave out to use the saved one", false)
                        .str("currency", "Currency of the amount, such as KES or USD", false)
                        .str("remarks", "A short note", false))
                .summary(a -> "Withdraw " + a.get("amount") + " " + a.getOrDefault("currency", "") + " to "
                        + a.get("provider") + (a.get("destination") == null ? " (your saved account)" : " " + a.get("destination"))).build());
        out.add(tool("set_preferred_currency").about("Choose which currency the wallet shows amounts in.")
                .roles(r).risk(Risk.WRITE).put(Target.WALLET, "/wallet/preferred-currency")
                .args(Schema.obj().str("currency", "A three letter code such as KES, USD or EUR", true))
                .summary(a -> "Show your wallet in " + a.get("currency")).build());
        out.add(tool("save_mpesa_phone").about("Save the Safaricom number used for M-Pesa deposits and withdrawals.")
                .roles(r).risk(Risk.WRITE).put(Target.WALLET, "/wallet/mpesa-phone")
                .args(Schema.obj().str("mpesaPhoneNumber", "Number such as 0712345678", true))
                .summary(a -> "Save " + a.get("mpesaPhoneNumber") + " as your M-Pesa number").build());
        out.add(tool("save_paypal_email").about("Save the PayPal email used for withdrawals.")
                .roles(r).risk(Risk.WRITE).put(Target.WALLET, "/wallet/paypal-email")
                .args(Schema.obj().str("paypalEmail", "The PayPal email", true))
                .summary(a -> "Save " + a.get("paypalEmail") + " as your PayPal email").build());
        out.add(tool("freeze_my_wallet").about("Freeze the wallet so nothing can leave it. Use at once if the person fears theft.")
                .roles(r).risk(Risk.SAFE_WRITE).put(Target.WALLET, "/wallet/freeze").build());
        out.add(tool("unfreeze_my_wallet").about("Unfreeze the wallet.")
                .roles(r).risk(Risk.WRITE).put(Target.WALLET, "/wallet/unfreeze")
                .summary(a -> "Unfreeze your wallet so money can move again").build());
    }

    // pickups and septic: client side

    private static void clientRequests(List<ToolSpec> out, boolean septic) {
        String base = septic ? "/api/v1/sewage-requests" : "/api/v1/collections";
        String noun = septic ? "septic request" : "pickup";
        String k = septic ? "septic" : "pickup";
        Set<String> client = Set.of(Roles.CLIENT);

        out.add(tool("list_my_" + k + "s").about("The person's " + noun + "s, newest first, with status and price.")
                .roles(client).get(Target.COLLECTION, base + "/mine")
                .args(Schema.obj().str("status", "Only this status", false, STATUS)
                        .bool("active", "Only the ones still open", false)).build());
        out.add(tool("get_" + k).about("Full details of one " + noun + ".")
                .roles(Roles.CLIENT, Roles.COLLECTOR).get(Target.COLLECTION, base + "/{id}")
                .args(Schema.obj().str("id", "The id from the list", true)).build());

        Schema create = Schema.obj();
        if (septic) {
            create.integer("tankVolumeLiters", "Size of the tank in litres", true, 1, 1_000_000)
                    .str("urgency", "How soon it is needed", true, "STANDARD", "URGENT");
        } else {
            create.str("wasteType", "Kind of waste", true, WASTE);
        }
        create.str("scheduledAt", "When to come. " + TIME_HELP, true)
                .str("savedLocationId", "A saved place id from list_saved_places. Use this or location", false)
                .object("location", "A new place. Use this or savedLocationId", false, location());
        if (septic) {
            create.str("accessNotes", "How to get to the tank", false);
        }
        create.str("notes", "Anything else the collector should know", false)
                .positive("quotedPrice", "The price the person offers in US dollars, optional", false);
        out.add(tool("request_" + k).about("Book a " + noun + ". Needs a time and either a saved place or a new location with coordinates.")
                .roles(client).risk(Risk.WRITE).post(Target.COLLECTION, base)
                .args(create)
                .summary(a -> "Book a " + (septic ? "septic service" : "pickup of " + a.get("wasteType") + " waste")
                        + " for " + a.get("scheduledAt")
                        + (a.get("savedLocationId") != null ? " at your saved place"
                        : a.get("location") instanceof Map<?, ?> l ? " at " + l.get("address") : "")
                        + (a.get("quotedPrice") == null ? "" : ", offering $" + a.get("quotedPrice"))).build());

        if (!septic) {
            out.add(tool("update_pickup").about("Change the time, place, waste type or notes of a pickup that has not started.")
                    .roles(client).risk(Risk.WRITE).put(Target.COLLECTION, base + "/{id}")
                    .args(Schema.obj().str("id", "The pickup id", true)
                            .str("wasteType", "New kind of waste", false, WASTE)
                            .str("scheduledAt", "New time. " + TIME_HELP, false)
                            .str("savedLocationId", "A saved place id", false)
                            .object("location", "A new place", false, location())
                            .str("notes", "New notes", false))
                    .summary(a -> "Change pickup " + a.get("id")
                            + (a.get("scheduledAt") == null ? "" : " to " + a.get("scheduledAt"))).build());
        }
        out.add(tool("cancel_" + k).about("Cancel a " + noun + ".").roles(client).risk(Risk.WRITE)
                .delete(Target.COLLECTION, base + "/{id}")
                .args(Schema.obj().str("id", "The id", true).str("reason", "Why", false))
                .summary(a -> "Cancel " + noun + " " + a.get("id")
                        + (a.get("reason") == null ? "" : " because \"" + a.get("reason") + "\"")).build());
        out.add(tool("assign_collector_to_" + k).about("Choose a collector for a " + noun + ". Find one with list_collectors.")
                .roles(client).risk(Risk.WRITE).put(Target.COLLECTION, base + "/{id}/assign").query("collectorId")
                .args(Schema.obj().str("id", "The id", true).str("collectorId", "The collector's id", true))
                .summary(a -> "Assign collector " + a.get("collectorId") + " to " + noun + " " + a.get("id")).build());
        out.add(tool("set_" + k + "_price").about("Set the price the person offers for a " + noun + ", in US dollars.")
                .roles(client).risk(Risk.WRITE).put(Target.COLLECTION, base + "/{id}/quote").query("quotedPrice")
                .args(Schema.obj().str("id", "The id", true).positive("quotedPrice", "Price in US dollars", true))
                .summary(a -> "Set the price of " + noun + " " + a.get("id") + " to $" + a.get("quotedPrice")).build());
        out.add(tool("confirm_" + k + "_done").about("Confirm that the " + noun + " was completed properly.")
                .roles(client).risk(Risk.WRITE).put(Target.COLLECTION, base + "/{id}/confirm")
                .args(Schema.obj().str("id", "The id", true))
                .summary(a -> "Confirm " + noun + " " + a.get("id") + " was completed").build());
        out.add(tool("dispute_" + k).about("Say the " + noun + " was not done properly.")
                .roles(client).risk(Risk.WRITE).put(Target.COLLECTION, base + "/{id}/dispute").query("reason")
                .args(Schema.obj().str("id", "The id", true).str("reason", "What went wrong", true))
                .summary(a -> "Dispute " + noun + " " + a.get("id") + ": \"" + a.get("reason") + "\"").build());
        out.add(tool("pay_for_" + k).about("Pay for a " + noun + " from the wallet at the agreed price.")
                .roles(client).risk(Risk.MONEY).post(Target.COLLECTION, base + "/{id}/pay")
                .args(Schema.obj().str("id", "The id", true))
                .summary(a -> "Pay for " + noun + " " + a.get("id") + " from your wallet").build());
        out.add(tool("rate_" + k).about("Rate a finished " + noun + " from 1 to 5 stars.")
                .roles(client).risk(Risk.WRITE).post(Target.COLLECTION, base + "/{id}/rating")
                .args(Schema.obj().str("id", "The id", true)
                        .integer("score", "Stars from 1 to 5", true, 1, 5)
                        .str("comment", "What to say", false))
                .summary(a -> "Rate " + noun + " " + a.get("id") + " with " + a.get("score") + " stars").build());
    }

    // jobs: collector side

    private static void collectorJobs(List<ToolSpec> out, boolean septic) {
        String base = septic ? "/api/v1/sewage-requests" : "/api/v1/collections";
        String noun = septic ? "septic job" : "pickup job";
        String k = septic ? "septic" : "pickup";
        Set<String> collector = Set.of(Roles.COLLECTOR);

        out.add(tool("list_my_" + k + "_jobs").about("Jobs assigned to the collector.")
                .roles(collector).get(Target.COLLECTION, base + "/assigned")
                .args(Schema.obj().str("status", "Only this status", false, STATUS)
                        .bool("active", "Only open jobs", false)).build());
        out.add(tool("find_open_" + k + "_jobs").about("Open " + noun + "s near a point that the collector can take.")
                .roles(collector).get(Target.COLLECTION, base + "/nearby")
                .args(Schema.obj().num("lat", "Latitude", true).num("lng", "Longitude", true)
                        .num("radiusKm", "Search radius in kilometres", false)).build());
        out.add(tool("accept_" + k + "_job").about("Accept a " + noun + ".").roles(collector).risk(Risk.WRITE)
                .put(Target.COLLECTION, base + "/{id}/accept")
                .args(Schema.obj().str("id", "The job id", true))
                .summary(a -> "Accept " + noun + " " + a.get("id")).build());
        out.add(tool("decline_" + k + "_job").about("Decline a " + noun + ".").roles(collector).risk(Risk.WRITE)
                .put(Target.COLLECTION, base + "/{id}/decline").query("reason")
                .args(Schema.obj().str("id", "The job id", true).str("reason", "Why", false))
                .summary(a -> "Decline " + noun + " " + a.get("id")).build());
        out.add(tool("update_" + k + "_job_status").about("Move a " + noun + " forward: start it or mark it done.")
                .roles(collector).risk(Risk.WRITE).put(Target.COLLECTION, base + "/{id}/status").query("status")
                .args(Schema.obj().str("id", "The job id", true)
                        .str("status", "The new status", true, "IN_PROGRESS", "COMPLETED"))
                .summary(a -> "Mark " + noun + " " + a.get("id") + " as " + a.get("status")).build());
    }

    // requests: staff side

    private static void staffRequests(List<ToolSpec> out, boolean septic) {
        String base = septic ? "/api/v1/admin/sewage-requests" : "/api/v1/admin/collections";
        String noun = septic ? "septic request" : "pickup";
        String k = septic ? "septic" : "pickup";

        Schema search = Schema.obj().str("status", "Only this status", false, STATUS)
                .str("paymentStatus", "Only this payment status", false, PAY_STATUS)
                .str("clientId", "Only this client", false)
                .str("collectorId", "Only this collector", false);
        if (!septic) {
            search.str("wasteType", "Only this kind of waste", false, WASTE);
        }
        out.add(tool("staff_search_" + k + "s").about("Search all " + noun + "s on the platform.")
                .roles(STAFF).get(Target.COLLECTION, base).args(search).build());
        out.add(tool("staff_get_" + k).about("Full details of any " + noun + ".")
                .roles(STAFF).get(Target.COLLECTION, base + "/{id}")
                .args(Schema.obj().str("id", "The id", true)).build());
        out.add(tool("staff_assign_" + k).about("Assign a collector to any " + noun + ".")
                .roles(OPS_STAFF).risk(Risk.WRITE).put(Target.COLLECTION, base + "/{id}/assign").query("collectorId")
                .args(Schema.obj().str("id", "The id", true).str("collectorId", "The collector's id", true))
                .summary(a -> "Assign collector " + a.get("collectorId") + " to " + noun + " " + a.get("id")).build());
        out.add(tool("staff_set_" + k + "_status").about("Change the status of any " + noun + ".")
                .roles(OPS_STAFF).risk(Risk.WRITE).put(Target.COLLECTION, base + "/{id}/status").query("status", "reason")
                .args(Schema.obj().str("id", "The id", true).str("status", "New status", true, STATUS)
                        .str("reason", "Why", false))
                .summary(a -> "Set " + noun + " " + a.get("id") + " to " + a.get("status")
                        + (a.get("reason") == null ? "" : " because \"" + a.get("reason") + "\"")).build());
        out.add(tool("staff_set_" + k + "_price").about("Set the quoted price of any " + noun + ", in US dollars.")
                .roles(OPS_STAFF).risk(Risk.WRITE).put(Target.COLLECTION, base + "/{id}/quote").query("quotedPrice")
                .args(Schema.obj().str("id", "The id", true).positive("quotedPrice", "Price in US dollars", true))
                .summary(a -> "Set the price of " + noun + " " + a.get("id") + " to $" + a.get("quotedPrice")).build());
        out.add(tool("staff_set_" + k + "_payment_status").about("Change the payment status of any " + noun + ". This changes what the books say.")
                .roles(MONEY_STAFF).risk(Risk.MONEY).put(Target.COLLECTION, base + "/{id}/payment-status").query("paymentStatus")
                .args(Schema.obj().str("id", "The id", true).str("paymentStatus", "New payment status", true, PAY_STATUS))
                .summary(a -> "Mark the payment of " + noun + " " + a.get("id") + " as " + a.get("paymentStatus")).build());
    }

    // places and repeating pickups

    private static void placesAndSchedules(List<ToolSpec> out) {
        Set<String> client = Set.of(Roles.CLIENT);
        out.add(tool("list_saved_places").about("The person's saved places with their ids.")
                .roles(client).get(Target.COLLECTION, "/api/v1/saved-locations/mine").build());
        out.add(tool("save_place").about("Save a place such as Home or Office for later bookings.")
                .roles(client).risk(Risk.WRITE).post(Target.COLLECTION, "/api/v1/saved-locations")
                .args(Schema.obj().str("label", "A name for the place", true)
                        .object("location", "The place", true, location()))
                .summary(a -> "Save \"" + a.get("label") + "\" as a place").build());
        out.add(tool("delete_saved_place").about("Remove a saved place.")
                .roles(client).risk(Risk.WRITE).delete(Target.COLLECTION, "/api/v1/saved-locations/{id}")
                .args(Schema.obj().str("id", "The saved place id", true))
                .summary(a -> "Delete saved place " + a.get("id")).build());
        out.add(tool("list_repeating_pickups").about("The person's repeating pickup schedules.")
                .roles(client).get(Target.COLLECTION, "/api/v1/schedules/mine").build());
        out.add(tool("create_repeating_pickup").about("Set up a pickup that repeats.")
                .roles(client).risk(Risk.WRITE).post(Target.COLLECTION, "/api/v1/schedules")
                .args(Schema.obj().str("frequency", "How often", true, "DAILY", "WEEKLY", "BIWEEKLY", "MONTHLY")
                        .str("dayOfWeek", "Day of the week", true, DAYS)
                        .str("preferredTime", "Time of day as HH:mm, local time", false)
                        .strings("wasteTypes", "Kinds of waste", true, WASTE)
                        .object("location", "Where", true, location()))
                .summary(a -> "Repeat a pickup " + String.valueOf(a.get("frequency")).toLowerCase() + " on "
                        + String.valueOf(a.get("dayOfWeek")).toLowerCase()).build());
        out.add(tool("delete_repeating_pickup").about("Stop a repeating pickup.")
                .roles(client).risk(Risk.WRITE).delete(Target.COLLECTION, "/api/v1/schedules/{id}")
                .args(Schema.obj().str("id", "The schedule id", true))
                .summary(a -> "Stop repeating pickup " + a.get("id")).build());
        out.add(tool("find_collectors_near").about("Collectors working near a point.")
                .roles(Roles.CLIENT, Roles.OPERATIONS, Roles.ADMIN, Roles.SUPPORT)
                .get(Target.COLLECTION, "/api/v1/collectors/nearby")
                .args(Schema.obj().num("lat", "Latitude", true).num("lng", "Longitude", true)
                        .num("radiusKm", "Radius in kilometres", false)).build());
    }

    // complaints

    private static void complaints(List<ToolSpec> out) {
        out.add(tool("list_my_complaints").about("Complaints the person has filed.")
                .roles(Roles.FIELD).get(Target.COLLECTION, "/api/v1/complaints/mine").build());
        out.add(tool("file_complaint").about("File a complaint about a pickup or septic job.")
                .roles(Roles.FIELD).risk(Risk.WRITE).post(Target.COLLECTION, "/api/v1/complaints")
                .args(Schema.obj().str("collectionRequestId", "The id of the pickup or job it is about", true)
                        .str("category", "What kind of problem", true,
                                "MISSED_PICKUP", "DAMAGE", "RUDE_BEHAVIOR", "BILLING", "OTHER")
                        .str("description", "What happened", true))
                .summary(a -> "File a " + String.valueOf(a.get("category")).toLowerCase().replace('_', ' ')
                        + " complaint: \"" + a.get("description") + "\"").build());
        out.add(tool("staff_list_complaints").about("Search all complaints.")
                .roles(STAFF).get(Target.COLLECTION, "/api/v1/admin/complaints")
                .args(Schema.obj().str("status", "Only this status", false, "OPEN", "IN_REVIEW", "RESOLVED")
                        .str("category", "Only this kind", false,
                                "MISSED_PICKUP", "DAMAGE", "RUDE_BEHAVIOR", "BILLING", "OTHER")
                        .str("reporterId", "Only from this person", false)
                        .str("collectionRequestId", "Only about this job", false)).build());
        out.add(tool("staff_get_complaint").about("One complaint in full.")
                .roles(STAFF).get(Target.COLLECTION, "/api/v1/admin/complaints/{id}")
                .args(Schema.obj().str("id", "The complaint id", true)).build());
        out.add(tool("staff_set_complaint_status").about("Move a complaint to a new status.")
                .roles(Set.of(Roles.ADMIN, Roles.SUPPORT, Roles.OPERATIONS)).risk(Risk.WRITE)
                .put(Target.COLLECTION, "/api/v1/admin/complaints/{id}/status").query("status")
                .args(Schema.obj().str("id", "The complaint id", true)
                        .str("status", "New status", true, "OPEN", "IN_REVIEW", "RESOLVED"))
                .summary(a -> "Set complaint " + a.get("id") + " to " + a.get("status")).build());
    }

    // staff dashboards

    private static void staffDashboards(List<ToolSpec> out) {
        out.add(tool("platform_overview").about("Platform analytics for the last days: requests, revenue, collectors, trends.")
                .roles(SEE_OPS).get(Target.COLLECTION, "/api/v1/admin/analytics/overview")
                .args(Schema.obj().integer("days", "How many days back, default 30", false, 1, 365)).build());
        out.add(tool("live_operations").about("What is happening right now: active jobs and collectors on the road.")
                .roles(SEE_OPS).get(Target.COLLECTION, "/api/v1/admin/ops/live").build());
        out.add(tool("system_health").about("Health of the collection system.")
                .roles(Set.of(Roles.ADMIN, Roles.OPERATIONS)).get(Target.COLLECTION, "/api/v1/admin/system/health").build());
        out.add(tool("platform_stats").about("Headline request numbers.")
                .roles(SEE_OPS).get(Target.COLLECTION, "/api/v1/admin/stats").build());
        out.add(tool("revenue_stats").about("Revenue numbers.")
                .roles(SEE_OPS).get(Target.COLLECTION, "/api/v1/admin/stats/revenue").build());
        out.add(tool("requests_per_day").about("How many requests came in each day.")
                .roles(SEE_OPS).get(Target.COLLECTION, "/api/v1/admin/stats/requests-per-day").build());
        out.add(tool("collector_performance").about("How each collector is doing.")
                .roles(SEE_OPS).get(Target.COLLECTION, "/api/v1/admin/stats/collectors").build());
        out.add(tool("complaint_stats").about("Complaint numbers by status and kind.")
                .roles(STAFF).get(Target.COLLECTION, "/api/v1/admin/stats/complaints").build());
    }

    // staff: people and applications

    private static void staffPeople(List<ToolSpec> out) {
        out.add(tool("staff_search_users").about("Search the users the collection service knows, by role or text.")
                .roles(STAFF).get(Target.COLLECTION, "/api/v1/admin/users")
                .args(Schema.obj().str("q", "Name, email or phone", false)
                        .str("role", "Only this role", false, "CLIENT", "COLLECTOR", "ADMIN", "OPERATIONS", "FINANCE", "SUPPORT")
                        .bool("active", "Only active people", false)).build());
        out.add(tool("staff_get_user").about("One user's details with their activity.")
                .roles(STAFF).get(Target.COLLECTION, "/api/v1/admin/users/{id}")
                .args(Schema.obj().str("id", "The user id", true)).build());
        out.add(tool("admin_user_overview").about("User counts by role and state.")
                .roles(Roles.ADMIN).get(Target.AUTH, "/users/admin/overview").build());
        out.add(tool("admin_list_users").about("List accounts with filters.")
                .roles(Roles.ADMIN).get(Target.AUTH, "/users")
                .args(Schema.obj().str("search", "Name or email", false)
                        .str("role", "Only this role", false, "CLIENT", "COLLECTOR", "ADMIN", "OPERATIONS", "FINANCE", "SUPPORT")
                        .bool("verified", "Only verified", false)
                        .bool("active", "Only active", false)).build());
        out.add(tool("admin_deactivate_user").about("Switch an account off so the person cannot sign in.")
                .roles(Roles.ADMIN).risk(Risk.WRITE).put(Target.AUTH, "/users/{id}/deactivate")
                .args(Schema.obj().str("id", "The user id", true))
                .summary(a -> "Deactivate account " + a.get("id")).build());
        out.add(tool("admin_activate_user").about("Switch an account back on.")
                .roles(Roles.ADMIN).risk(Risk.WRITE).put(Target.AUTH, "/users/{id}/activate")
                .args(Schema.obj().str("id", "The user id", true))
                .summary(a -> "Activate account " + a.get("id")).build());
        out.add(tool("admin_verify_user").about("Mark an account as verified.")
                .roles(Roles.ADMIN).risk(Risk.WRITE).put(Target.AUTH, "/users/{id}/verify")
                .args(Schema.obj().str("id", "The user id", true))
                .summary(a -> "Mark account " + a.get("id") + " as verified").build());
        out.add(tool("security_summary").about("Account security overview across the platform.")
                .roles(Roles.ADMIN).get(Target.AUTH, "/security/admin/summary").build());
        out.add(tool("security_events").about("Recent security events across the platform.")
                .roles(Roles.ADMIN).get(Target.AUTH, "/security/admin/events").build());
        out.add(tool("admin_revoke_user_sessions").about("Sign a person out everywhere. Use when an account may be compromised.")
                .roles(Roles.ADMIN).risk(Risk.WRITE).post(Target.AUTH, "/security/admin/users/{userId}/revoke-sessions")
                .args(Schema.obj().str("userId", "The user id", true))
                .summary(a -> "Sign out account " + a.get("userId") + " on every device").build());

        out.add(tool("list_collector_applications").about("Applications from people who want to become collectors.")
                .roles(STAFF).get(Target.AUTH, "/collector-applications")
                .args(Schema.obj().str("q", "Name or email", false)
                        .strings("status", "Only these statuses", false, APP_STATUS)
                        .bool("unassigned", "Only ones nobody is reviewing", false)
                        .integer("page", "Page number from 0", false, 0, 1000)
                        .integer("size", "Per page, up to 50", false, 1, 50)).build());
        out.add(tool("collector_application_stats").about("How many applications are in each state.")
                .roles(STAFF).get(Target.AUTH, "/collector-applications/stats").build());
        out.add(tool("get_collector_application").about("One application in full.")
                .roles(STAFF).get(Target.AUTH, "/collector-applications/{id}")
                .args(Schema.obj().str("id", "The application id", true)).build());
        out.add(tool("claim_collector_application").about("Take an application to review it yourself.")
                .roles(OPS_STAFF).risk(Risk.WRITE).post(Target.AUTH, "/collector-applications/{id}/claim")
                .args(Schema.obj().str("id", "The application id", true))
                .summary(a -> "Take application " + a.get("id") + " for review").build());
        out.add(tool("set_collector_application_status").about("Move an application forward, send it back for more information, or reject it.")
                .roles(OPS_STAFF).risk(Risk.WRITE).patch(Target.AUTH, "/collector-applications/{id}/status")
                .args(Schema.obj().str("id", "The application id", true)
                        .str("status", "New status", true, APP_STATUS)
                        .str("note", "A note the applicant will see", false)
                        .str("internalNote", "A note only staff will see", false))
                .summary(a -> "Set application " + a.get("id") + " to " + a.get("status")
                        + (a.get("note") == null ? "" : " with the note \"" + a.get("note") + "\"")).build());
        out.add(tool("add_application_note").about("Add a staff only note to an application.")
                .roles(STAFF).risk(Risk.WRITE).post(Target.AUTH, "/collector-applications/{id}/notes")
                .args(Schema.obj().str("id", "The application id", true).str("note", "The note", true))
                .summary(a -> "Add the note \"" + a.get("note") + "\" to application " + a.get("id")).build());
        out.add(tool("promote_applicant_to_collector").about("Approve an accepted application so the person becomes a collector.")
                .roles(Roles.ADMIN).risk(Risk.WRITE).post(Target.AUTH, "/collector-applications/{id}/promote")
                .args(Schema.obj().str("id", "The application id", true).str("note", "A note", false))
                .summary(a -> "Make the applicant of " + a.get("id") + " a collector").build());
    }

    // staff: finance

    private static void staffFinance(List<ToolSpec> out) {
        Set<String> see = SEE_OPS;
        out.add(tool("finance_summary").about("Money overview of the whole platform.")
                .roles(see).get(Target.WALLET, "/admin/finance/reports/summary").build());
        out.add(tool("finance_daily_report").about("The money report for one day.")
                .roles(see).get(Target.WALLET, "/admin/finance/reports/daily")
                .args(Schema.obj().str("date", "The day as YYYY-MM-DD", true)).build());
        out.add(tool("finance_balance_overview").about("Total wallet balances held by currency.")
                .roles(see).get(Target.WALLET, "/admin/finance/reports/balance-overview")
                .args(Schema.obj().integer("topN", "How many top wallets to show", false, 1, 50)).build());
        out.add(tool("finance_deposits").about("All deposits on the platform.")
                .roles(see).get(Target.WALLET, "/admin/finance/deposits")
                .args(Schema.obj().str("userId", "Only this user", false)
                        .str("status", "Only this status", false)
                        .str("provider", "Only this payment method", false)
                        .str("fromDate", "From YYYY-MM-DD", false)
                        .str("toDate", "To YYYY-MM-DD", false)).build());
        out.add(tool("finance_disbursements").about("All withdrawals on the platform.")
                .roles(see).get(Target.WALLET, "/admin/finance/disbursements")
                .args(Schema.obj().str("userId", "Only this user", false)
                        .str("status", "Only this status", false)).build());
        out.add(tool("finance_transfers").about("All transfers between wallets.")
                .roles(see).get(Target.WALLET, "/admin/finance/transfers").build());
        out.add(tool("finance_payments").about("All payments for jobs.")
                .roles(see).get(Target.WALLET, "/admin/finance/payments").build());
        out.add(tool("finance_ledger").about("The full money ledger.")
                .roles(see).get(Target.WALLET, "/admin/finance/ledger").build());
        out.add(tool("find_wallets").about("Find wallets by name, email or number.")
                .roles(see).get(Target.WALLET, "/admin/wallet/wallets/search")
                .args(Schema.obj().str("query", "What to look for", true)).build());
        out.add(tool("get_user_wallet").about("One user's wallet.")
                .roles(see).get(Target.WALLET, "/admin/wallet/wallets/{userId}")
                .args(Schema.obj().str("userId", "The user id", true)).build());
        out.add(tool("wallet_transactions_all").about("Every wallet transaction on the platform.")
                .roles(see).get(Target.WALLET, "/admin/wallet/transactions").build());
        out.add(tool("pending_reconciliation").about("Deposits and withdrawals waiting for a decision.")
                .roles(see).get(Target.WALLET, "/admin/reconciliation/pending").build());
        out.add(tool("gateway_balances").about("What each payment gateway holds.")
                .roles(see).get(Target.WALLET, "/admin/gateway-balances").build());
        out.add(tool("exchange_rates_admin").about("The exchange rates in use.")
                .roles(see).get(Target.WALLET, "/admin/exchange-rates").build());

        out.add(tool("freeze_user_wallet").about("Freeze a person's wallet.")
                .roles(MONEY_STAFF).risk(Risk.WRITE).put(Target.WALLET, "/admin/wallet/wallets/{userId}/freeze")
                .args(Schema.obj().str("userId", "The user id", true))
                .summary(a -> "Freeze the wallet of user " + a.get("userId")).build());
        out.add(tool("unfreeze_user_wallet").about("Unfreeze a person's wallet.")
                .roles(MONEY_STAFF).risk(Risk.WRITE).put(Target.WALLET, "/admin/wallet/wallets/{userId}/unfreeze")
                .args(Schema.obj().str("userId", "The user id", true))
                .summary(a -> "Unfreeze the wallet of user " + a.get("userId")).build());
        out.add(tool("approve_deposit").about("Approve a deposit waiting in reconciliation, which credits the wallet.")
                .roles(MONEY_STAFF).risk(Risk.MONEY).post(Target.WALLET, "/admin/reconciliation/deposits/{depositId}/approve")
                .args(Schema.obj().str("depositId", "The deposit id", true))
                .summary(a -> "Approve deposit " + a.get("depositId") + " and credit the wallet").build());
        out.add(tool("reject_deposit").about("Reject a deposit waiting in reconciliation.")
                .roles(MONEY_STAFF).risk(Risk.MONEY).post(Target.WALLET, "/admin/reconciliation/deposits/{depositId}/reject").query("reason")
                .args(Schema.obj().str("depositId", "The deposit id", true).str("reason", "Why", true))
                .summary(a -> "Reject deposit " + a.get("depositId") + ": \"" + a.get("reason") + "\"").build());
        out.add(tool("approve_withdrawal").about("Approve a withdrawal waiting in reconciliation, which pays it out.")
                .roles(MONEY_STAFF).risk(Risk.MONEY).post(Target.WALLET, "/admin/reconciliation/disbursements/{disbursementId}/approve")
                .args(Schema.obj().str("disbursementId", "The withdrawal id", true))
                .summary(a -> "Approve withdrawal " + a.get("disbursementId") + " and pay it out").build());
        out.add(tool("reject_withdrawal").about("Reject a withdrawal waiting in reconciliation.")
                .roles(MONEY_STAFF).risk(Risk.MONEY).post(Target.WALLET, "/admin/reconciliation/disbursements/{disbursementId}/reject").query("reason")
                .args(Schema.obj().str("disbursementId", "The withdrawal id", true).str("reason", "Why", true))
                .summary(a -> "Reject withdrawal " + a.get("disbursementId") + ": \"" + a.get("reason") + "\"").build());
    }
}
