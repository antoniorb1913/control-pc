using System.Globalization;
using System.Text;

namespace ControlPc.SensorService.Sensors;

internal static class DisplayText
{
    public static string GetDisplayName(string? value, string fallback)
    {
        if (string.IsNullOrWhiteSpace(value))
        {
            return fallback;
        }

        var builder = new StringBuilder(value.Length);
        var pendingSpace = false;

        for (var index = 0; index < value.Length; index++)
        {
            var character = value[index];

            if (char.IsHighSurrogate(character) &&
                index + 1 < value.Length &&
                char.IsLowSurrogate(value[index + 1]))
            {
                AppendSeparator(builder, ref pendingSpace);
                builder.Append(character);
                builder.Append(value[++index]);
                continue;
            }

            if (char.IsSurrogate(character) ||
                char.IsControl(character) ||
                char.GetUnicodeCategory(character) == UnicodeCategory.Format)
            {
                return fallback;
            }

            if (char.IsWhiteSpace(character))
            {
                pendingSpace = builder.Length > 0;
                continue;
            }

            AppendSeparator(builder, ref pendingSpace);
            builder.Append(character);
        }

        return builder.Length == 0 ? fallback : builder.ToString();
    }

    private static void AppendSeparator(StringBuilder builder, ref bool pendingSpace)
    {
        if (pendingSpace)
        {
            builder.Append(' ');
            pendingSpace = false;
        }
    }
}
