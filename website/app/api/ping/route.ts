import { NextResponse } from "next/server";

async function redisPipeline(commands: (string | number)[][]) {
  const url = process.env.UPSTASH_REDIS_REST_URL;
  const token = process.env.UPSTASH_REDIS_REST_TOKEN;
  if (!url || !token) return null;

  const res = await fetch(`${url}/pipeline`, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${token}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify(commands),
    cache: "no-store",
  });
  if (!res.ok) return null;
  return res.json();
}

export async function POST(req: Request) {
  try {
    const body = await req.json();
    const deviceId = String(body.deviceId || "").trim().slice(0, 64);
    if (!deviceId) {
      return NextResponse.json({ ok: false, error: "missing deviceId" }, { status: 400 });
    }

    const version = String(body.version || "1.0").slice(0, 20);
    const model = String(body.model || "Android").slice(0, 40);
    const isNew = Boolean(body.isNew);
    const country = req.headers.get("x-vercel-ip-country") || "IN";

    const now = Date.now();
    const fiveMinAgo = now - 5 * 60 * 1000;
    const today = new Date().toISOString().slice(0, 10); // YYYY-MM-DD (UTC)

    // Store in Upstash Redis (free tier REST API - zero extra npm packages needed)
    await redisPipeline([
      ["SADD", "leovonix:all_users", deviceId],
      ["SADD", `leovonix:daily:${today}`, deviceId],
      ["EXPIRE", `leovonix:daily:${today}`, 60 * 60 * 48],
      ["ZADD", "leovonix:live", now, deviceId],
      ["ZREMRANGEBYSCORE", "leovonix:live", 0, fiveMinAgo],
    ]);

    // Optional instant Telegram alert on brand new install
    const tgToken = process.env.TG_BOT_TOKEN;
    const tgChatId = process.env.TG_CHAT_ID;
    if (isNew && tgToken && tgChatId) {
      const msg =
        `🆕 *New LEOVONIX App Install!*\n` +
        `📱 Device: ${model}\n` +
        `📦 Version: v${version}\n` +
        `🌍 Country: ${country}`;

      await fetch(`https://api.telegram.org/bot${tgToken}/sendMessage`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          chat_id: tgChatId,
          text: msg,
          parse_mode: "Markdown",
        }),
      }).catch(() => {});
    }

    return NextResponse.json({ ok: true });
  } catch {
    return NextResponse.json({ ok: false }, { status: 400 });
  }
}
