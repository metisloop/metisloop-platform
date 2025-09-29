package metisloop.shared.lib.model

/** Model name constants for different vendors and capabilities */
object ModelNames {

    object Groq {
        object Chat {
            const val LLAMA_4_MAVERICK = "meta-llama/llama-4-maverick-17b-128e-instruct"
        }
    }

    object OpenAI {
        object Chat {
            const val GPT_5 = "gpt-5"
            const val GPT_5_MINI = "gpt-5-mini"
            const val GPT_5_NANO = "gpt-5-nano"
            const val GPT_4O = "gpt-4o"
            const val GPT_4O_MINI = "gpt-4o-mini"
            const val GPT_4O_NANO = "gpt-4o-nano"
            const val GPT_4_TURBO = "gpt-4-turbo"
            const val GPT_4 = "gpt-4"
            const val GPT_3_5_TURBO = "gpt-3.5-turbo"
            const val GPT_4_1_MINI = "gpt-4.1-mini"
        }

        object Image {
            const val GPT_4O = "gpt-4o"
        }
    }

    object Anthropic {
        object Chat {
            const val CLAUDE_OPUS_4_1 = "claude-opus-4-1"
            const val CLAUDE_OPUS_4 = "claude-opus-4-0"
            const val CLAUDE_SONNET_4 = "claude-sonnet-4-0"
            const val CLAUDE_SONNET_3_7 = "claude-3-7-sonnet-latest"
            const val CLAUDE_SONNET_3_5 = "claude-3-5-sonnet-latest"
            const val CLAUDE_HAIKU_3_5 = "claude-3-5-haiku-latest"
        }
    }

    object ImageSizes {
        const val SIZE_1024x1024 = "1024x1024"
        const val SIZE_1792x1024 = "1792x1024"
        const val SIZE_1024x1792 = "1024x1792"
        const val SIZE_1536x1024 = "1536x1024"
    }

    object ImageQuality {
        const val STANDARD = "standard"
        const val HD = "hd"
        const val HIGH = "high"
    }

    object ImageStyle {
        const val VIVID = "vivid"
        const val NATURAL = "natural"
    }
}
