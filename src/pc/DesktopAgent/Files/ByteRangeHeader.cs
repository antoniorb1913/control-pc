using System.Globalization;

namespace ControlPc.DesktopAgent.Files;

internal enum ByteRangeParseResult
{
    NotPresent = 0,
    Valid = 1,
    Invalid = 2,
}

internal readonly record struct ByteRange(long Start, long End);

internal static class ByteRangeHeader
{
    private const string Prefix = "bytes=";

    public static ByteRangeParseResult TryParseDownload(
        string? header,
        long totalLength,
        out ByteRange? range)
    {
        range = null;

        if (string.IsNullOrWhiteSpace(header))
        {
            return ByteRangeParseResult.NotPresent;
        }

        if (totalLength <= 0)
        {
            return ByteRangeParseResult.Invalid;
        }

        var text = header.Trim();

        if (!text.StartsWith(Prefix, StringComparison.OrdinalIgnoreCase))
        {
            return ByteRangeParseResult.Invalid;
        }

        var specification = text[Prefix.Length..].Trim();

        if (specification.Length == 0 || specification.Contains(','))
        {
            return ByteRangeParseResult.Invalid;
        }

        var dashIndex = specification.IndexOf('-');

        if (dashIndex < 0)
        {
            return ByteRangeParseResult.Invalid;
        }

        var startText = specification[..dashIndex].Trim();
        var endText = specification[(dashIndex + 1)..].Trim();

        if (startText.Length == 0)
        {
            if (!TryParseNonNegative(endText, out var suffixLength) || suffixLength == 0)
            {
                return ByteRangeParseResult.Invalid;
            }

            var length = Math.Min(suffixLength, totalLength);
            range = new ByteRange(totalLength - length, totalLength - 1);
            return ByteRangeParseResult.Valid;
        }

        if (!TryParseNonNegative(startText, out var start) || start >= totalLength)
        {
            return ByteRangeParseResult.Invalid;
        }

        long end;

        if (endText.Length == 0)
        {
            end = totalLength - 1;
        }
        else if (!TryParseNonNegative(endText, out end) || end < start)
        {
            return ByteRangeParseResult.Invalid;
        }

        if (end >= totalLength)
        {
            end = totalLength - 1;
        }

        range = new ByteRange(start, end);
        return ByteRangeParseResult.Valid;
    }

    public static bool TryParseUploadContentRange(
        string? header,
        out ByteRange range,
        out long totalLength)
    {
        range = default;
        totalLength = 0;

        if (string.IsNullOrWhiteSpace(header))
        {
            return false;
        }

        var text = header.Trim();

        if (text.Length <= 5
            || !text.StartsWith("bytes", StringComparison.OrdinalIgnoreCase)
            || !char.IsWhiteSpace(text[5]))
        {
            return false;
        }

        var specification = text[5..].Trim();
        var slashIndex = specification.IndexOf('/');

        if (slashIndex <= 0 || slashIndex == specification.Length - 1)
        {
            return false;
        }

        var totalText = specification[(slashIndex + 1)..].Trim();
        var rangeText = specification[..slashIndex].Trim();
        var dashIndex = rangeText.IndexOf('-');

        if (dashIndex <= 0 || dashIndex == rangeText.Length - 1)
        {
            return false;
        }

        if (!TryParseNonNegative(rangeText[..dashIndex].Trim(), out var start)
            || !TryParseNonNegative(rangeText[(dashIndex + 1)..].Trim(), out var end)
            || end < start
            || !TryParseNonNegative(totalText, out totalLength)
            || totalLength <= 0
            || end >= totalLength)
        {
            return false;
        }

        range = new ByteRange(start, end);
        return true;
    }

    private static bool TryParseNonNegative(string text, out long value)
    {
        return long.TryParse(text, NumberStyles.None, CultureInfo.InvariantCulture, out value);
    }
}
