using ControlPc.DesktopAgent.Files;

namespace ControlPc.DesktopAgent.Tests;

public sealed class ByteRangeHeaderTests
{
    [Theory]
    [InlineData("bytes=2-5", 2, 5)]
    [InlineData("bytes=2-", 2, 9)]
    [InlineData("bytes=-3", 7, 9)]
    [InlineData("bytes=0-99", 0, 9)]
    public void ParsesDownloadRanges(string header, long expectedStart, long expectedEnd)
    {
        var result = ByteRangeHeader.TryParseDownload(header, 10, out var range);

        Assert.Equal(ByteRangeParseResult.Valid, result);
        Assert.Equal(new ByteRange(expectedStart, expectedEnd), range);
    }

    [Fact]
    public void ReportsMissingAndInvalidDownloadRanges()
    {
        Assert.Equal(
            ByteRangeParseResult.NotPresent,
            ByteRangeHeader.TryParseDownload(null, 10, out var missing));
        Assert.Null(missing);
        Assert.Equal(ByteRangeParseResult.Invalid, ByteRangeHeader.TryParseDownload("items=0-1", 10, out _));
        Assert.Equal(ByteRangeParseResult.Invalid, ByteRangeHeader.TryParseDownload("bytes=10-12", 10, out _));
        Assert.Equal(ByteRangeParseResult.Invalid, ByteRangeHeader.TryParseDownload("bytes=5-2", 10, out _));
        Assert.Equal(ByteRangeParseResult.Invalid, ByteRangeHeader.TryParseDownload("bytes=0-1,3-4", 10, out _));
        Assert.Equal(ByteRangeParseResult.Invalid, ByteRangeHeader.TryParseDownload("bytes=-0", 10, out _));
        Assert.Equal(ByteRangeParseResult.Invalid, ByteRangeHeader.TryParseDownload("bytes=0-0", 0, out _));
    }

    [Theory]
    [InlineData("bytes 0-3/10", 0, 3, 10)]
    [InlineData("bytes 8-9/10", 8, 9, 10)]
    public void ParsesUploadContentRanges(
        string header,
        long expectedStart,
        long expectedEnd,
        long expectedTotal)
    {
        var parsed = ByteRangeHeader.TryParseUploadContentRange(header, out var range, out var total);

        Assert.True(parsed);
        Assert.Equal(new ByteRange(expectedStart, expectedEnd), range);
        Assert.Equal(expectedTotal, total);
    }

    [Theory]
    [InlineData(null)]
    [InlineData("")]
    [InlineData("bytes */10")]
    [InlineData("bytes 0-9/*")]
    [InlineData("bytes 0-10/10")]
    [InlineData("bytes 5-2/10")]
    [InlineData("bytes 0-1")]
    public void RejectsInvalidUploadContentRanges(string? header)
    {
        Assert.False(ByteRangeHeader.TryParseUploadContentRange(header, out _, out _));
    }
}
