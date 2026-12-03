// Compartido por stripe-billing y stripe-webhook: cliente de Stripe, cliente administrador de Supabase,
// la conversión de una suscripción de Stripe a la fila de public.subscriptions (que lee get_access_status)
// y la configuración automática (precio, webhook y portal).
import Stripe from "npm:stripe@17.7.0";
import { createClient, type SupabaseClient } from "npm:@supabase/supabase-js@2.117.2";

export class ConfigError extends Error {}

export function env(name: string, fallback?: string): string {
  const v = Deno.env.get(name)?.trim();
  if (v) return v;
  if (fallback !== undefined) return fallback;
  throw new ConfigError(`Falta la variable de entorno ${name}`);
}

export function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store" },
  });
}

export function stripeClient(): Stripe {
  return new Stripe(env("STRIPE_SECRET_KEY"), { httpClient: Stripe.createFetchHttpClient() });
}

function secretKey(): string {
  const dict = Deno.env.get("SUPABASE_SECRET_KEYS");
  if (dict) {
    try {
      const parsed = JSON.parse(dict) as Record<string, string>;
      if (parsed.default) return parsed.default;
      const first = Object.values(parsed).find((v) => typeof v === "string" && v);
      if (first) return first;
    } catch { /* se intenta la llave anterior */ }
  }
  return env("SUPABASE_SERVICE_ROLE_KEY");
}

export function adminClient(): SupabaseClient {
  return createClient(env("SUPABASE_URL"), secretKey(), {
    auth: { persistSession: false, autoRefreshToken: false, detectSessionInUrl: false },
  });
}

const HOUR = 3_600_000;
const DAY = 24 * HOUR;

type State = "pending" | "active" | "in_grace" | "on_hold" | "paused" | "canceled" | "expired";

function mapState(s: Stripe.Subscription): State {
  switch (s.status) {
    case "active":
    case "trialing":
      return s.cancel_at_period_end ? "canceled" : "active";
    case "past_due": return "in_grace";
    case "unpaid": return "on_hold";
    case "paused": return "paused";
    case "incomplete": return "pending";
    default: return "expired";   // canceled, incomplete_expired
  }
}

/** Fin del periodo pagado. En versiones recientes de la API vive en cada concepto de la suscripción. */
function periodEnd(s: Stripe.Subscription): number | null {
  // deno-lint-ignore no-explicit-any
  const top = (s as any).current_period_end as number | undefined;
  // deno-lint-ignore no-explicit-any
  const item = (s.items?.data?.[0] as any)?.current_period_end as number | undefined;
  const v = top ?? item;
  return typeof v === "number" ? v * 1000 : null;
}

/** Busca el dueño de la suscripción: metadatos o la tabla de clientes de Stripe. */
export async function ownerOf(admin: SupabaseClient, s: Stripe.Subscription): Promise<string | null> {
  const meta = s.metadata?.user_id;
  if (meta && /^[0-9a-f-]{36}$/i.test(meta)) return meta;
  const customer = typeof s.customer === "string" ? s.customer : s.customer?.id;
  if (!customer) return null;
  const { data } = await admin.from("stripe_customers").select("user_id").eq("customer_id", customer).maybeSingle();
  return (data?.user_id as string | undefined) ?? null;
}

/** Guarda el estado de la suscripción; get_access_status la usa igual que las de Google Play. */
export async function saveSubscription(admin: SupabaseClient, s: Stripe.Subscription, fromWebhook: boolean) {
  const userId = await ownerOf(admin, s);
  if (!userId) throw new Error(`Suscripción ${s.id} sin dueño conocido`);
  const state = mapState(s);
  const end = periodEnd(s);
  const graceDays = Number.parseInt(env("STRIPE_GRACE_DAYS", "7"), 10) || 7;
  let entitledUntil: number | null = null;
  if (end !== null) {
    if (state === "active") entitledUntil = end + 24 * HOUR;
    else if (state === "canceled") entitledUntil = end;
    else if (state === "in_grace") entitledUntil = end + graceDays * DAY;
  }
  const now = new Date().toISOString();
  const row = {
    purchase_token: s.id,
    user_id: userId,
    product_id: s.items?.data?.[0]?.price?.id ?? "stripe",
    state,
    expires_at: end !== null ? new Date(end).toISOString() : null,
    entitled_until: entitledUntil !== null ? new Date(entitledUntil).toISOString() : null,
    auto_renewing: (s.status === "active" || s.status === "trialing") && !s.cancel_at_period_end,
    acknowledged: true,
    order_id: typeof s.latest_invoice === "string" ? s.latest_invoice : s.latest_invoice?.id ?? null,
    test_purchase: !s.livemode,
    provider: "stripe",
    last_verified_at: now,
    ...(fromWebhook ? { last_notification_at: now } : {}),
  };
  const { error } = await admin.from("subscriptions").upsert(row, { onConflict: "purchase_token" });
  if (error) throw error;
  return { state, entitled_until: row.entitled_until, expires_at: row.expires_at, auto_renewing: row.auto_renewing };
}

// ------------------------------------------------------------------ Configuración automática
// Con solo STRIPE_SECRET_KEY la app queda lista: el producto, el precio, el webhook y el portal se crean en Stripe
// la primera vez y se recuerdan en public.stripe_config (solo el servidor la lee). Cada modo (prueba o real) tiene
// los suyos. STRIPE_PRICE_ID y STRIPE_WEBHOOK_SECRET siguen funcionando si se definen a mano.

const PRICE_LOOKUP_KEY = "vendofacil_mensual";
const WEBHOOK_EVENTS: Stripe.WebhookEndpointCreateParams.EnabledEvent[] = [
  "checkout.session.completed",
  "customer.subscription.created", "customer.subscription.updated", "customer.subscription.deleted",
  "customer.subscription.paused", "customer.subscription.resumed",
  "invoice.paid", "invoice.payment_failed",
];

export function stripeMode(): "live" | "test" {
  return env("STRIPE_SECRET_KEY").startsWith("sk_live") || env("STRIPE_SECRET_KEY").startsWith("rk_live") ? "live" : "test";
}

async function getConfig(admin: SupabaseClient, key: string): Promise<string | null> {
  const { data } = await admin.from("stripe_config").select("value").eq("key", key).maybeSingle();
  return (data?.value as string | undefined) ?? null;
}

async function setConfig(admin: SupabaseClient, key: string, value: string) {
  const { error } = await admin.from("stripe_config").upsert({ key, value, updated_at: new Date().toISOString() });
  if (error) throw error;
}

/** Precio mensual: STRIPE_PRICE_ID, o el que tenga la clave "vendofacil_mensual", o uno nuevo ($199 MXN). */
export async function ensurePrice(stripe: Stripe): Promise<string> {
  const fixed = Deno.env.get("STRIPE_PRICE_ID")?.trim();
  if (fixed) return fixed;
  const found = await stripe.prices.list({ lookup_keys: [PRICE_LOOKUP_KEY], active: true, limit: 1 });
  if (found.data[0]) return found.data[0].id;
  const amount = Number.parseInt(env("STRIPE_PRICE_CENTS", "19900"), 10) || 19900;
  const product = await stripe.products.create({
    name: "Vendo Fácil",
    description: "Ventas, agenda, clientes, membresías y respaldo en la nube para tu negocio.",
  }, { idempotencyKey: `vf-product-${stripeMode()}` });
  const price = await stripe.prices.create({
    product: product.id,
    currency: env("STRIPE_CURRENCY", "mxn"),
    unit_amount: amount,
    recurring: { interval: "month" },
    lookup_key: PRICE_LOOKUP_KEY,
    tax_behavior: "inclusive",
    nickname: "Mensual",
  }, { idempotencyKey: `vf-price-${stripeMode()}-${amount}` });
  log("stripe_price_created", { mode: stripeMode(), amount });
  return price.id;
}

/** Webhook hacia stripe-webhook: se crea una vez por modo y su secreto de firma se guarda en stripe_config. */
export async function ensureWebhook(stripe: Stripe, admin: SupabaseClient): Promise<void> {
  if (Deno.env.get("STRIPE_WEBHOOK_SECRET")?.trim()) return;
  const key = `webhook_secret_${stripeMode()}`;
  if (await getConfig(admin, key)) return;
  const url = `${env("SUPABASE_URL")}/functions/v1/stripe-webhook`;
  // Si ya existe uno nuestro sin secreto guardado (no se puede volver a leer), se borra y se crea otro.
  const existing = await stripe.webhookEndpoints.list({ limit: 100 });
  for (const w of existing.data) if (w.url === url) await stripe.webhookEndpoints.del(w.id);
  const created = await stripe.webhookEndpoints.create({ url, enabled_events: WEBHOOK_EVENTS, description: "Vendo Fácil: suscripciones" });
  if (!created.secret) throw new Error("Stripe no devolvió el secreto del webhook");
  await setConfig(admin, key, created.secret);
  log("stripe_webhook_created", { mode: stripeMode() });
}

/** Secreto de firma del webhook para el modo actual. */
export async function webhookSecret(admin: SupabaseClient): Promise<string> {
  const fixed = Deno.env.get("STRIPE_WEBHOOK_SECRET")?.trim();
  if (fixed) return fixed;
  const s = await getConfig(admin, `webhook_secret_${stripeMode()}`);
  if (!s) throw new ConfigError("El webhook de Stripe aún no se configura: abre Suscripción en la app una vez.");
  return s;
}

/** Portal de facturación: cambiar tarjeta, ver facturas y cancelar al final del periodo. */
export async function ensurePortal(stripe: Stripe, admin: SupabaseClient): Promise<string> {
  const key = `portal_config_${stripeMode()}`;
  const saved = await getConfig(admin, key);
  if (saved) return saved;
  const cfg = await stripe.billingPortal.configurations.create({
    business_profile: { headline: "Vendo Fácil: administra tu suscripción" },
    features: {
      payment_method_update: { enabled: true },
      invoice_history: { enabled: true },
      customer_update: { enabled: true, allowed_updates: ["email", "address", "tax_id"] },
      subscription_cancel: { enabled: true, mode: "at_period_end", cancellation_reason: {
        enabled: true, options: ["too_expensive", "missing_features", "unused", "other"] } },
    },
  });
  await setConfig(admin, key, cfg.id);
  return cfg.id;
}

export const log = (event: string, data: Record<string, unknown> = {}) =>
  console.log(JSON.stringify({ event, ...data }));
