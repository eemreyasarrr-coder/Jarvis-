import express from "express";

const app = express();
app.use(express.json({ limit: "32kb" }));

const PORT = process.env.PORT || 3000;
const OPENAI_API_KEY = process.env.OPENAI_API_KEY;
const APP_TOKEN = process.env.JARVIS_APP_TOKEN;
const MODEL = process.env.OPENAI_MODEL || "gpt-6.2-astra";

app.get("/health", (_req, res) => res.json({ ok: true, service: "JARVIS AI" }));

app.post("/chat", async (req, res) => {
  try {
    if (!OPENAI_API_KEY || !APP_TOKEN) {
      return res.status(503).json({ error: "Sunucu yapılandırılmamış." });
    }
    const auth = req.headers.authorization || "";
    if (auth !== `Bearer ${APP_TOKEN}`) return res.status(401).json({ error: "Yetkisiz." });

    const message = String(req.body?.message || "").trim();
    if (!message || message.length > 6000) return res.status(400).json({ error: "Mesaj boş veya çok uzun." });

    const upstream = await fetch("https://api.openai.com/v1/responses", {
      method: "POST",
      headers: {
        "Authorization": `Bearer ${OPENAI_API_KEY}`,
        "Content-Type": "application/json"
      },
      body: JSON.stringify({
        model: MODEL,
        instructions: "Sen JARVIS adlı Türkçe konuşan, güvenli ve yardımcı bir telefon asistanısın. Kısa, net ve doğal cevap ver. Telefonda bir işlemi gerçekten yapmadıysan yaptığını iddia etme.",
        input: message
      })
    });

    const data = await upstream.json();
    if (!upstream.ok) {
      console.error("OpenAI API error", upstream.status, data);
      return res.status(502).json({ error: "Yapay zekâ servisi yanıt vermedi." });
    }

    const reply = (data.output || [])
      .filter(item => item.type === "message")
      .flatMap(item => item.content || [])
      .filter(part => part.type === "output_text")
      .map(part => part.text)
      .join("\n").trim();

    return res.json({ reply: reply || "Şu anda yanıt oluşturamadım." });
  } catch (err) {
    console.error(err);
    return res.status(500).json({ error: "Sunucu hatası." });
  }
});

app.listen(PORT, () => console.log(`JARVIS backend listening on ${PORT}`));
