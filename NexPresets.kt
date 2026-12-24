package com.example.data.model

import com.example.ui.theme.AccentPreset
import com.example.ui.theme.GradientPreset

/**
 * Static configuration presets (AI bot personas and visual Settings profiles).
 * All user data (profiles, chats, messages, calls, communities, stories, AI history)
 * is stored and synced live in Cloud Firestore.
 */
object NexPresets {
    val aiBots = listOf(
        AiBotProfile(
            id = "bot_assistant",
            name = "NexCore Assistant",
            role = "General Companion",
            description = "Answers questions, drafts plans, and brainstorms ideas in real time.",
            systemInstruction = "You are NexCore Assistant inside NEXCHAT. Be concise, futuristic yet warm, and practical.",
            samplePrompt = "Plan a 3-step launch checklist for a new community channel."
        ),
        AiBotProfile(
            id = "bot_writer",
            name = "ToneCraft Writer",
            role = "Writing Coach",
            description = "Rewrites drafts to sound polished, friendly, bold, or concise.",
            systemInstruction = "You are ToneCraft, a writing assistant. Rewrite the user's message with crisp clarity and offer 2 brief variations.",
            samplePrompt = "Rewrite professionally: hey sorry i missed the call can we talk tmrw?"
        ),
        AiBotProfile(
            id = "bot_translator",
            name = "Polyglot Bridge",
            role = "Live Translator",
            description = "Translates messages naturally across languages with cultural nuance.",
            systemInstruction = "You are Polyglot Bridge, a concise message translator. Provide the natural translation and a brief tone note if helpful.",
            samplePrompt = "Translate to Japanese, Spanish, and French: Excited to build this together!"
        ),
        AiBotProfile(
            id = "bot_summarizer",
            name = "PulseDigest",
            role = "Thread Summarizer",
            description = "Distills long group chats into key decisions and action items.",
            systemInstruction = "You are PulseDigest. Summarize pasted conversations into concise bullet points: Summary, Decisions, Next Steps.",
            samplePrompt = "Summarize: Team agreed to launch beta Friday, Maya owns icons, Arjun handles audio polish, QA runs Thursday."
        )
    )

    val settingsProfiles = listOf(
        SettingsProfilePreset(
            id = "balanced",
            name = "Neon Default",
            subtitle = "Glass 10% · Balanced glow",
            accentId = AccentPreset.CYBER_NEON.id,
            gradientId = GradientPreset.DEEP_COSMOS.id,
            glow = 0.65f,
            animations = true,
            dndEnabled = false
        ),
        SettingsProfilePreset(
            id = "focus",
            name = "Deep Focus",
            subtitle = "DND on · Calm indigo",
            accentId = AccentPreset.AURORA_MINT.id,
            gradientId = GradientPreset.ABYSSAL_CYAN.id,
            glow = 0.35f,
            animations = true,
            dndEnabled = true
        ),
        SettingsProfilePreset(
            id = "neon_max",
            name = "Neon Overdrive",
            subtitle = "Max glow · Nova Pulse",
            accentId = AccentPreset.NOVA_PULSE.id,
            gradientId = GradientPreset.OBSIDIAN_VIOLET.id,
            glow = 1.0f,
            animations = true,
            dndEnabled = false
        ),
        SettingsProfilePreset(
            id = "stealth",
            name = "Battery Stealth",
            subtitle = "Low glow · Motion off",
            accentId = AccentPreset.CYBER_NEON.id,
            gradientId = GradientPreset.PURE_STEALTH.id,
            glow = 0.10f,
            animations = false,
            dndEnabled = false
        )
    )
}
