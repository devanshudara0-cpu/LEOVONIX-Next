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

async function getGithubDownloads(): Promise<number> {
  try {
    const res = await fetch(
      "https://api.github.com/repos/devanshudara0-cpu/LEOVONIX-Next/releases",
      {
        headers: { "User-Agent": "LEOVONIX-Stats-Bot" },
        cache: "no-store",
      }
    );
    if (!res.ok) return 0;
    const releases = await res.json();
    let total = 0;
    for (const rel of releases) {
      for (const asset of rel.assets || []) {
        if (String(asset.name || "").endsWith(".apk")) {
          total += Number(asset.download_count || 0);
        }
      }
    }
    return total;
  } catch {
    return 0;
  }
}

async function buildStatsMessage(): Promise<string> {
  const now = Date.now();
  const fiveMinAgo = now - 5 * 60 * 1000;
  const today = new Date().toISOString().slice(0, 10);

  const [redisRes, ghDownloads] = await Promise.all([
    redisPipeline([
      ["ZREMRANGEBYSCORE", "leovonix:live", 0, fiveMinAgo],
      ["ZCARD", "leovonix:live"],
      ["SCARD", `leovonix:daily:${today}`],
      ["SCARD", "leovonix:all_users"],
    ]),
    getGithubDownloads(),
  ]);

  const liveNow = redisRes?.[1]?.result ?? 0;
  const todayActive = redisRes?.[2]?.result ?? 0;
  const trackedInstalls = redisRes?.[3]?.result ?? 0;
  const redisStatus = redisRes ? "Connected ✅" : "Not Connected ⚠️";

  return (
    `📊 *LEOVONIX Live Dashboard*\n\n` +
    `🟢 *Live in App Now:* ${liveNow}\n` +
    `📅 *Active Today:* ${todayActive}\n` +
    `📱 *Tracked App Installs:* ${trackedInstalls}\n` +
    `📥 *GitHub APK Downloads:* ${ghDownloads}\n\n` +
    `⚙️ Redis DB: ${redisStatus}`
  );
}

export async function POST(req: Request) {
  try {
    const token = process.env.TG_BOT_TOKEN;
    if (!token) return NextResponse.json({ ok: false }, { status: 500 });

    const update = await req.json();
    const message = update.message;
    const callback = update.callback_query;

    const chatId = message?.chat?.id || callback?.message?.chat?.id;
    const text = message?.text || "";
    const callbackData = callback?.data || "";

    if (!chatId) return NextResponse.json({ ok: true });

    // Optional: restrict stats to owner if TG_CHAT_ID is set
    const ownerId = process.env.TG_CHAT_ID;
    if (ownerId && String(chatId) !== String(ownerId)) {
      return NextResponse.json({ ok: true });
    }

    if (
      text.startsWith("/start") ||
      text.startsWith("/stats") ||
      callbackData === "refresh_stats"
    ) {
      const statsText = await buildStatsMessage();
      const replyMarkup = {
        inline_keyboard: [[{ text: "🔄 Refresh Live Stats", callback_data: "refresh_stats" }]],
      };

      if (callback) {
        await fetch(`https://api.telegram.org/bot${token}/answerCallbackQuery`, {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ callback_query_id: callback.id, text: "Updated!" }),
        });
        await fetch(`https://api.telegram.org/bot${token}/editMessageText`, {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({
            chat_id: chatId,
            message_id: callback.message.message_id,
            text: statsText,
            parse_mode: "Markdown",
            reply_markup: replyMarkup,
          }),
        });
      } else {
        await fetch(`https://api.telegram.org/bot${token}/sendMessage`, {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({
            chat_id: chatId,
            text: statsText,
            parse_mode: "Markdown",
            reply_markup: replyMarkup,
          }),
        });
      }
    }

    return NextResponse.json({ ok: true });
  } catch {
    return NextResponse.json({ ok: true });
  }
}
