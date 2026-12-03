// Pagos de la suscripción del dueño con Stripe (requiere sesión de la app).
// POST { "action": "checkout" | "portal" | "refresh" | "price" }
//   checkout → { url } de Stripe Checkout (o del portal si ya tiene una suscripción viva)
//   portal   → { url } del portal de facturación (cambiar tarjeta, cancelar, facturas)
//   refresh  → vuelve a leer las suscripciones en Stripe y actualiza el acceso
//   price    → { amount, currency, interval, trial_days } para mostrar el precio en la app
// Solo requiere el secreto STRIPE_SECRET_KEY: el resto (precio, webhook, portal) se crea solo la primera vez.
import { adminClient, ConfigError, ensurePortal, ensurePrice, ensureWebhook, env, json, log, saveSubscription, stripeClient } from "../_shared/stripe.ts";
import type Stripe from "npm:stripe@17.7.0";

const DEFAULT_RETURN = "https://aangeld2.github.io/punto-de-venta/pago-listo.html";

Deno.serve(async (req) => {
  if (req.method !== "POST") return json({ ok: false, error: "method_not_allowed" }, 405);
  try {
    const stripe = stripeClient();
    const admin = adminClient();

    const token = (req.headers.get("Authorization") ?? "").replace(/^Bearer\s+/i, "");
    const { data: auth, error: authError } = await admin.auth.getUser(token);
    if (authError || !auth?.user) return json({ ok: false, error: "not_authenticated" }, 401);
    const user = auth.user;

    const body = await req.json().catch(() => ({})) as { action?: string };
    const action = body.action ?? "checkout";

    // Primera vez: producto, precio y webhook se crean solos en Stripe.
    const price = await ensurePrice(stripe);
    await ensureWebhook(stripe, admin);

    if (action === "price") {
      const p = await stripe.prices.retrieve(price);
      return json({ ok: true, amount: p.unit_amount, currency: p.currency, interval: p.recurring?.interval ?? "month",
                    interval_count: p.recurring?.interval_count ?? 1,
                    trial_days: Number.parseInt(env("STRIPE_TRIAL_DAYS", "7"), 10) || 0 });
    }

    // Cliente de Stripe de este usuario (uno por cuenta).
    const { data: existing } = await admin.from("stripe_customers").select("customer_id").eq("user_id", user.id).maybeSingle();
    let customerId = existing?.customer_id as string | undefined;
    if (!customerId) {
      const c = await stripe.customers.create({
        email: user.email ?? undefined,
        name: (user.user_metadata?.full_name as string | undefined) ?? undefined,
        metadata: { user_id: user.id },
      }, { idempotencyKey: `customer-${user.id}` });
      customerId = c.id;
      const { error } = await admin.from("stripe_customers").upsert({ user_id: user.id, customer_id: customerId });
      if (error) throw error;
    }

    const returnUrl = env("STRIPE_RETURN_URL", DEFAULT_RETURN);
    const subs = await stripe.subscriptions.list({ customer: customerId, status: "all", limit: 10 });
    const live = subs.data.filter((s: Stripe.Subscription) => ["active", "trialing", "past_due", "unpaid", "paused"].includes(s.status));

    if (action === "refresh") {
      let last: unknown = null;
      for (const s of subs.data) last = await saveSubscription(admin, s, false);
      log("stripe_refresh", { user: user.id.slice(0, 8), count: subs.data.length });
      return json({ ok: true, subscriptions: subs.data.length, last });
    }

    if (action === "portal" || (action === "checkout" && live.length > 0)) {
      const configuration = await ensurePortal(stripe, admin);
      const portal = await stripe.billingPortal.sessions.create({ customer: customerId, return_url: returnUrl, configuration });
      return json({ ok: true, url: portal.url, kind: "portal" });
    }

    if (action !== "checkout") return json({ ok: false, error: "unknown_action" }, 400);
    const trialDays = Number.parseInt(env("STRIPE_TRIAL_DAYS", "7"), 10) || 0;
    const session = await stripe.checkout.sessions.create({
      mode: "subscription",
      customer: customerId,
      client_reference_id: user.id,
      line_items: [{ price, quantity: 1 }],
      // Prueba gratis solo la primera vez: quien ya tuvo una suscripción paga desde el primer día.
      subscription_data: {
        metadata: { user_id: user.id },
        ...(subs.data.length === 0 && trialDays > 0 ? { trial_period_days: trialDays } : {}),
      },
      allow_promotion_codes: true,
      locale: "auto",
      success_url: `${returnUrl}?estado=listo`,
      cancel_url: `${returnUrl}?estado=cancelado`,
    });
    return json({ ok: true, url: session.url, kind: "checkout" });
  } catch (e) {
    if (e instanceof ConfigError) {
      log("stripe_billing_misconfigured", { message: e.message });
      return json({ ok: false, error: "server_misconfigured", message: e.message }, 500);
    }
    log("stripe_billing_error", { message: String(e).slice(0, 300) });
    return json({ ok: false, error: "stripe_error", message: String((e as Error)?.message ?? e).slice(0, 200) }, 502);
  }
});
