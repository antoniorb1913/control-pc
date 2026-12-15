using System.Globalization;
using System.Text;

namespace ControlPc.DesktopAgent.Devices;

internal static class DeviceNameValidator
{
    public static bool TryNormalize(string? value, out string normalized)
    {
        normalized = string.Empty;

        if (string.IsNullOrWhiteSpace(value))
        {
            return false;
        }

        var trimmed = value.Trim();
        var builder = new StringBuilder(trimmed.Length);
        var previousWasWhitespace = false;

        for (var index = 0; index < trimmed.Length; index++)
        {
            var character = trimmed[index];

            if (char.IsHighSurrogate(character))
            {
                if (index + 1 >= trimmed.Length || !char.IsLowSurrogate(trimmed[index + 1]))
                {
                    return false;
                }

                builder.Append(character);
                builder.Append(trimmed[index + 1]);
                index++;
                previousWasWhitespace = false;
                continue;
            }

            if (char.IsLowSurrogate(character))
            {
                return false;
            }

            var category = char.GetUnicodeCategory(character);

            if (category is UnicodeCategory.Control
                or UnicodeCategory.Format
                or UnicodeCategory.LineSeparator
                or UnicodeCategory.ParagraphSeparator)
            {
                return false;
            }

            if (char.IsWhiteSpace(character))
            {
                if (!previousWasWhitespace)
                {
                    builder.Append(' ');
                    previousWasWhitespace = true;
                }

                continue;
            }

            builder.Append(character);
            previousWasWhitespace = false;
        }

        var result = builder.ToString();

        if (result.Length is 0 or > AgentDefaults.DeviceNameMaxLength)
        {
            return false;
        }

        normalized = result;
        return true;
    }
}
