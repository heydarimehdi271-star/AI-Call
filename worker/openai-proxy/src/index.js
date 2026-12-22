export default {
  async fetch(request, env) {
    const cors = {
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Methods": "POST, OPTIONS",
      "Access-Control-Allow-Headers": "Content-Type",
      "Content-Type": "application/json"
    };
    if (request.method === "OPTIONS") return new Response(null, { headers: cors });
    if (request.method !== "POST") return Response.json({ error: "Method not allowed" }, { status: 405, headers: cors });
    if (!env.OPENAI_API_KEY) return Response.json({ error: "Server is not configured" }, { status: 503, headers: cors });
    try {
      const body = await request.json();
      const messages = Array.isArray(body.messages) ? body.messages.slice(-16) : [];
      if (!messages.length || messages.some(m => !["user", "assistant"].includes(m.role) || typeof m.content !== "string")) {
        return Response.json({ error: "Invalid messages" }, { status: 400, headers: cors });
      }
      const input = messages.map(m => ({ role: m.role, content: [{ type: "input_text", text: m.content.slice(0, 4000) }] }));
      const upstream = await fetch("https://api.openai.com/v1/responses", {
        method: "POST",
        headers: {
          "Authorization": `Bearer ${env.OPENAI_API_KEY}`,
          "Content-Type": "application/json"
        },
        body: JSON.stringify({
          model: env.OPENAI_MODEL || "gpt-5-mini",
          instructions: "You are the friendly AI voice in a simulated phone call. Reply naturally in Persian when the user uses Persian. Be concise, warm, mostly playful, occasionally humorous, and respectful. Never claim to be a real person. Keep the conversation age-appropriate.",
          input,
          max_output_tokens: 350,
          store: false
        })
      });
      const data = await upstream.json();
      if (!upstream.ok) {
        return Response.json({ error: "AI service request failed", status: upstream.status }, { status: 502, headers: cors });
      }
      const reply = (data.output || [])
        .filter(item => item.type === "message")
        .flatMap(item => item.content || [])
        .filter(part => part.type === "output_text")
        .map(part => part.text)
        .join("\n").trim();
      if (!reply) return Response.json({ error: "Empty AI response" }, { status: 502, headers: cors });
      return Response.json({ reply }, { headers: cors });
    } catch (_) {
      return Response.json({ error: "Invalid request" }, { status: 400, headers: cors });
    }
  }
};
