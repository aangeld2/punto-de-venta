// Recibe los eventos de Stripe y actualiza public.subscriptions. La firma se verifica con STRIPE_WEBHOOK_SECRET o
// con el secreto del webhook que stripe-billing creó solo en Stripe (guardado en public.stripe_config).
import Stripe from "npm:stripe@17.7.0";
import { adminClient, ConfigError, json, log, saveSubscription, stripeClient, webhookSecret } from "../_shared/stripe.ts";

const cryptoProvider = Stripe.createSubtleCryptoProvider();

function subscriptionIdOf(obj: Record<string, unknown>): string | null {
  const direct = obj.subscription;
  if (typeof direct === "string") return direct;
  if (direct && typeof direct === "object" && typeof (direct as { id?: unknown }).id === "string") return (direct as { id: string }).id;
  // API reciente: invoice.parent.subscription_details.subscription
  // deno-lint-ignore no-explicit-any
  const nested = (obj as any)?.parent?.subscription_details?.subscription;
  return typeof nested === "string" ? nested : null;
}

Deno.serve(async (req) => {
  if (req.method !== "POST") return json({ ok: false, error: "method_not_allowed" }, 405);
  let stripe: Stripe;
  let secret: string;
  const admin = adminClient();
  try {
    stripe = stripeClient();
    secret = await webhookSecret(admin);
  } catch (e) {
    if (e instanceof ConfigError) return json({ ok: false, error: "server_misconfigured", message: e.message }, 500);
    throw e;
  }

  const signature = req.headers.get("stripe-signature");
  if (!signature) return json({ ok: false, error: "missing_signature" }, 400);
  const raw = await req.text();
  let event: Stripe.Event;
  try {
    event = await stripe.webhooks.constructEventAsync(raw, signature, secret, undefined, cryptoProvider);
  } catch (e) {
    log("stripe_webhook_bad_signature", { message: String(e).slice(0, 200) });
    return json({ ok: false, error: "bad_signature" }, 400);
  }

  try {
    let subId: string | null = null;
    switch (event.type) {
      case "checkout.session.completed": {
        const s = event.data.object as Stripe.Checkout.Session;
        if (s.mode === "subscription") {
          subId = typeof s.subscription === "string" ? s.subscription : s.subscription?.id ?? null;
          // Vincula el cliente de Stripe con la cuenta (por si se creó desde Checkout).
          const customer = typeof s.customer === "string" ? s.customer : s.customer?.id;
          if (customer && s.client_reference_id) {
            await admin.from("stripe_customers").upsert({ user_id: s.client_reference_id, customer_id: customer });
          }
        }
        break;
      }
      case "customer.subscription.created":
      case "customer.subscription.updated":
      case "customer.subscription.deleted":
      case "customer.subscription.paused":
      case "customer.subscription.resumed":
        subId = (event.data.object as Stripe.Subscription).id;
        break;
      case "invoice.paid":
      case "invoice.payment_failed":
        subId = subscriptionIdOf(event.data.object as unknown as Record<string, unknown>);
        break;
      default:
        return json({ ok: true, ignored: event.type });
    }
    if (!subId) return json({ ok: true, ignored: "no_subscription" });
    // Siempre se lee la versión actual: los eventos pueden llegar desordenados.
    const sub = await stripe.subscriptions.retrieve(subId);
    const saved = await saveSubscription(admin, sub, true);
    log("stripe_webhook_synced", { type: event.type, state: saved.state });
    return json({ ok: true, state: saved.state });
  } catch (e) {
    log("stripe_webhook_error", { type: event.type, message: String(e).slice(0, 300) });
    return json({ ok: false, error: "internal_error" }, 500);   // Stripe reintenta
  }
});
