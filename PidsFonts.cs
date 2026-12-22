using System.IO;
using System.Windows;
using System.Windows.Media;

namespace MTR.PIDS;

/// <summary>
/// Independent faces, applied per element instead of relying on WPF's glyph
/// fallback inside a single composite family:
///  - Latin: Myriad Pro Semibold — English text.
///  - Digits: Myriad Pro Semibold — every number on the board.
///  - Chinese: DFLiSongHK-W5 for Traditional, system faces for Simplified.
/// The settings panel keeps the embedded Myriad Pro + Noto Serif TC pair.
///
/// The display faces are copied next to the executable and loaded from their file
/// URI, because "./Resources/Fonts/#Name" does not resolve these CFF/OTF fonts.
/// Every candidate is verified by resolving a real glyph typeface and checking that
/// it comes from the requested file: FontFamily.GetTypefaces() and a plain
/// FontFamily(uri, name) both succeed for names WPF cannot actually render, which
/// silently left the text in the system default font (Microsoft YaHei UI here).
/// </summary>
public static class PidsFonts
{
    private static readonly string FontFolder =
        Path.Combine(AppContext.BaseDirectory, "Resources", "Fonts");

    /// <summary>Only used when the Semibold file is unavailable.</summary>
    private static readonly FontFamily MyriadRegular =
        LoadFace("MyriadPro-Regular.otf", ["Myriad Pro"]);

    /// <summary>English text on the PIDS display.</summary>
    public static readonly FontFamily Latin =
        LoadFace("MyriadPro-Semibold.otf",
            ["Myriad Pro", "Myriad Pro Semibold", "Myriad Pro Light"], MyriadRegular);

    /// <summary>Digits on the PIDS display — the same Semibold face as the text.</summary>
    public static readonly FontFamily Digits = Latin;

    /// <summary>Traditional Chinese on the PIDS display.</summary>
    public static readonly FontFamily ChineseTraditional =
        LoadFace("DFLiSongHK-W5.otf", ["DFLiSongHK W5", "DFLiSongHK-W5", "DFLiSongHK"],
            new FontFamily("Microsoft JhengHei UI, Microsoft YaHei UI, SimSun"));

    /// <summary>Simplified Chinese on the PIDS display.</summary>
    public static readonly FontFamily ChineseSimplified =
        new("Microsoft YaHei UI, SimSun");

    public static readonly FontFamily Settings =
        new("./Resources/Fonts/#Myriad Pro, ./Resources/Fonts/#Noto Serif TC, Microsoft YaHei UI, SimSun");

    private static FontFamily LoadFace(string fileName, string[] familyNames, FontFamily? fallback = null)
    {
        var uri = new Uri(Path.Combine(FontFolder, fileName));

        // 1. Name-based lookup inside this one file (the form that is known to work
        //    for these files), keeping only names that really produce its glyphs.
        foreach (var familyName in familyNames)
        {
            var candidate = new FontFamily(uri.AbsoluteUri + "#" + familyName);
            if (LoadsFrom(candidate, fileName)) return candidate;
        }

        // 2. Whatever families the file itself enumerates.
        try
        {
            foreach (var family in Fonts.GetFontFamilies(uri))
            {
                if (LoadsFrom(family, fileName)) return family;
            }
        }
        catch (Exception)
        {
            // Fall through to the fallback face.
        }

        // Last resort: an installed copy of the face, else a normal UI font — never a
        // name that resolves to nothing, which renders Latin in the CJK system font.
        return fallback ?? new FontFamily($"{familyNames[^1]}, Segoe UI");
    }

    /// <summary>
    /// True only when the family resolves a glyph typeface that comes from this file.
    /// A family whose name WPF cannot find renders in the system default font
    /// instead, which is exactly the silent failure this guards against.
    /// </summary>
    private static bool LoadsFrom(FontFamily family, string fileName)
    {
        foreach (var weight in new[] { FontWeights.Normal, FontWeights.SemiBold, FontWeights.Bold })
        {
            try
            {
                var typeface = new Typeface(family, FontStyles.Normal, weight, FontStretches.Normal);
                if (!typeface.TryGetGlyphTypeface(out var glyph)) continue;
                if (glyph.FontUri?.LocalPath.EndsWith(fileName, StringComparison.OrdinalIgnoreCase) == true)
                    return true;
            }
            catch (Exception)
            {
                // Try the next weight.
            }
        }

        return false;
    }
}
