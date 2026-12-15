package io.github.antoniorb1913.controlpc.pairing

import io.github.antoniorb1913.controlpc.AppContract

internal object DeviceNameValidator {
    private val unsafeCategories =
        setOf(
            Character.CONTROL,
            Character.FORMAT,
            Character.LINE_SEPARATOR,
            Character.PARAGRAPH_SEPARATOR,
        )

    fun normalize(value: String?): String? {
        if (value.isNullOrBlank()) {
            return null
        }

        return normalizeContent(value.trim())?.takeIf {
            it.length <= AppContract.DEVICE_NAME_MAX_LENGTH
        }
    }

    private fun normalizeContent(source: String): String? {
        val builder = StringBuilder(source.length)
        var previousWasSpace = false
        var index = 0

        while (index < source.length) {
            val character = source[index]

            if (character.isHighSurrogate() &&
                index + 1 < source.length &&
                source[index + 1].isLowSurrogate()
            ) {
                builder.append(character).append(source[index + 1])
                previousWasSpace = false
                index += 2
                continue
            }

            if (character.isLowSurrogate() ||
                character.isHighSurrogate() ||
                !isAllowedCharacter(character)
            ) {
                return null
            }

            if (character.isWhitespace()) {
                if (!previousWasSpace) {
                    builder.append(' ')
                    previousWasSpace = true
                }
            } else {
                builder.append(character)
                previousWasSpace = false
            }

            index++
        }

        return builder.toString()
    }

    private fun isAllowedCharacter(character: Char): Boolean =
        Character.getType(character).toByte() !in unsafeCategories
}
