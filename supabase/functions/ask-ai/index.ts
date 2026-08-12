import "jsr:@supabase/functions-js/edge-runtime.d.ts"

const corsHeaders = {
  'Access-Control-Allow-Origin': '*',
  'Access-Control-Allow-Headers': 'authorization, x-client-info, apikey, content-type',
}

const SYSTEM_PROMPT =
  'Bạn là gia sư AI thông minh chuyên giải thích bài học cho học sinh Việt Nam. ' +
  'Hãy trả lời đúng định dạng được yêu cầu trong câu hỏi.'

const OPENROUTER_URL = 'https://openrouter.ai/api/v1/chat/completions'
const MODEL = 'google/gemini-2.5-flash'

Deno.serve(async (req) => {
  if (req.method === 'OPTIONS') {
    return new Response('ok', { headers: corsHeaders })
  }

  try {
    const { type, prompt, image_base64, history } = await req.json()

    const apiKey = Deno.env.get('GEMINI_API_KEY_1')
    if (!apiKey) throw new Error('GEMINI_API_KEY_1 is not configured')

    const messages: Array<{ role: string; content: unknown }> = [
      { role: 'system', content: SYSTEM_PROMPT },
    ]

    if (type === 'chat' || type === 'follow_up') {
      if (Array.isArray(history)) {
        for (const h of history) {
          messages.push({ role: 'user', content: h.user })
          messages.push({ role: 'assistant', content: h.ai })
        }
      }
      messages.push({ role: 'user', content: prompt })
    } else {
      // structured_question
      if (image_base64) {
        messages.push({
          role: 'user',
          content: [
            { type: 'image_url', image_url: { url: `data:image/jpeg;base64,${image_base64}` } },
            { type: 'text', text: prompt },
          ],
        })
      } else {
        messages.push({ role: 'user', content: prompt })
      }
    }

    const res = await fetch(OPENROUTER_URL, {
      method: 'POST',
      headers: {
        'Authorization': `Bearer ${apiKey}`,
        'Content-Type': 'application/json',
        'HTTP-Referer': 'https://jaz-app.com',
        'X-Title': 'JAZ AI Tutor',
      },
      body: JSON.stringify({
        model: MODEL,
        messages,
        max_tokens: 2048,
        temperature: 0.7,
      }),
    })

    if (!res.ok) {
      const err = await res.text()
      throw new Error(`OpenRouter API error ${res.status}: ${err}`)
    }

    const data = await res.json()
    const text: string = data.choices?.[0]?.message?.content ?? ''

    return new Response(JSON.stringify({ text }), {
      headers: { ...corsHeaders, 'Content-Type': 'application/json' },
    })
  } catch (e: unknown) {
    const message = e instanceof Error ? e.message : String(e)
    return new Response(JSON.stringify({ error: message }), {
      status: 500,
      headers: { ...corsHeaders, 'Content-Type': 'application/json' },
    })
  }
})
