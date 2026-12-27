using System.Text.RegularExpressions;

namespace v2rayN.Converters;

/// <summary>
/// v2rayNG X: derive a country code + English country name from a server remark.
/// Windows does not render flag emoji, so the UI shows the ISO code badge instead.
/// </summary>
public static class CountryInfo
{
    private static readonly Dictionary<string, string> Names = new(StringComparer.OrdinalIgnoreCase)
    {
        ["DE"] = "Germany", ["NL"] = "Netherlands", ["FI"] = "Finland", ["TR"] = "Turkey",
        ["AE"] = "UAE", ["US"] = "United States", ["GB"] = "United Kingdom", ["UK"] = "United Kingdom",
        ["FR"] = "France", ["SE"] = "Sweden", ["PL"] = "Poland", ["AT"] = "Austria",
        ["CH"] = "Switzerland", ["SG"] = "Singapore", ["JP"] = "Japan", ["HK"] = "Hong Kong",
        ["IR"] = "Iran", ["CA"] = "Canada", ["AU"] = "Australia", ["IT"] = "Italy",
        ["ES"] = "Spain", ["NO"] = "Norway", ["DK"] = "Denmark", ["BE"] = "Belgium",
        ["CZ"] = "Czechia", ["RO"] = "Romania", ["BG"] = "Bulgaria", ["HU"] = "Hungary",
        ["IE"] = "Ireland", ["PT"] = "Portugal", ["GR"] = "Greece", ["UA"] = "Ukraine",
        ["RU"] = "Russia", ["KZ"] = "Kazakhstan", ["AM"] = "Armenia", ["GE"] = "Georgia",
        ["AZ"] = "Azerbaijan", ["IQ"] = "Iraq", ["QA"] = "Qatar", ["KW"] = "Kuwait",
        ["OM"] = "Oman", ["BH"] = "Bahrain", ["IN"] = "India", ["KR"] = "South Korea",
        ["TW"] = "Taiwan", ["MY"] = "Malaysia", ["TH"] = "Thailand", ["VN"] = "Vietnam",
        ["ID"] = "Indonesia", ["BR"] = "Brazil", ["MX"] = "Mexico", ["AR"] = "Argentina",
        ["ZA"] = "South Africa", ["IL"] = "Israel", ["EG"] = "Egypt", ["LT"] = "Lithuania",
        ["LV"] = "Latvia", ["EE"] = "Estonia", ["SK"] = "Slovakia", ["HR"] = "Croatia",
        ["RS"] = "Serbia", ["MD"] = "Moldova", ["IS"] = "Iceland", ["LU"] = "Luxembourg",
        ["MT"] = "Malta", ["CY"] = "Cyprus", ["AL"] = "Albania", ["ME"] = "Montenegro",
        ["MK"] = "North Macedonia", ["BA"] = "Bosnia", ["SI"] = "Slovenia", ["NZ"] = "New Zealand",
        ["CL"] = "Chile", ["CO"] = "Colombia", ["PE"] = "Peru", ["NG"] = "Nigeria",
        ["KE"] = "Kenya", ["PK"] = "Pakistan", ["BD"] = "Bangladesh", ["LK"] = "Sri Lanka",
        ["NP"] = "Nepal", ["UZ"] = "Uzbekistan", ["KG"] = "Kyrgyzstan", ["TJ"] = "Tajikistan",
        ["TM"] = "Turkmenistan", ["AF"] = "Afghanistan", ["SA"] = "Saudi Arabia", ["JO"] = "Jordan",
        ["LB"] = "Lebanon", ["SY"] = "Syria",
    };

    private static readonly Dictionary<string, string> Words = new(StringComparer.OrdinalIgnoreCase)
    {
        ["germany"] = "DE", ["deutschland"] = "DE", ["frankfurt"] = "DE", ["berlin"] = "DE", ["munich"] = "DE",
        ["netherlands"] = "NL", ["amsterdam"] = "NL", ["holland"] = "NL",
        ["finland"] = "FI", ["helsinki"] = "FI",
        ["turkey"] = "TR", ["turkiye"] = "TR", ["istanbul"] = "TR",
        ["emirates"] = "AE", ["dubai"] = "AE", ["uae"] = "AE",
        ["united states"] = "US", ["america"] = "US", ["new york"] = "US", ["los angeles"] = "US", ["dallas"] = "US", ["chicago"] = "US",
        ["united kingdom"] = "GB", ["london"] = "GB", ["england"] = "GB",
        ["france"] = "FR", ["paris"] = "FR",
        ["sweden"] = "SE", ["stockholm"] = "SE",
        ["poland"] = "PL", ["warsaw"] = "PL",
        ["austria"] = "AT", ["vienna"] = "AT",
        ["switzerland"] = "CH", ["zurich"] = "CH",
        ["singapore"] = "SG", ["japan"] = "JP", ["tokyo"] = "JP", ["hong kong"] = "HK",
        ["iran"] = "IR", ["tehran"] = "IR",
        ["canada"] = "CA", ["toronto"] = "CA", ["australia"] = "AU", ["sydney"] = "AU",
        ["italy"] = "IT", ["milan"] = "IT", ["spain"] = "ES", ["madrid"] = "ES",
        ["norway"] = "NO", ["oslo"] = "NO", ["denmark"] = "DK", ["belgium"] = "BE",
        ["czech"] = "CZ", ["prague"] = "CZ", ["romania"] = "RO", ["bucharest"] = "RO",
        ["bulgaria"] = "BG", ["sofia"] = "BG", ["hungary"] = "HU", ["budapest"] = "HU",
        ["ireland"] = "IE", ["dublin"] = "IE", ["portugal"] = "PT", ["lisbon"] = "PT",
        ["greece"] = "GR", ["ukraine"] = "UA", ["kyiv"] = "UA", ["russia"] = "RU", ["moscow"] = "RU",
        ["kazakhstan"] = "KZ", ["armenia"] = "AM", ["georgia"] = "GE", ["azerbaijan"] = "AZ",
        ["qatar"] = "QA", ["doha"] = "QA", ["kuwait"] = "KW", ["oman"] = "OM", ["bahrain"] = "BH",
        ["india"] = "IN", ["mumbai"] = "IN", ["korea"] = "KR", ["seoul"] = "KR",
        ["taiwan"] = "TW", ["malaysia"] = "MY", ["thailand"] = "TH", ["bangkok"] = "TH",
        ["vietnam"] = "VN", ["indonesia"] = "ID", ["brazil"] = "BR", ["mexico"] = "MX",
        ["israel"] = "IL", ["egypt"] = "EG", ["lithuania"] = "LT", ["latvia"] = "LV",
        ["estonia"] = "EE", ["slovakia"] = "SK", ["croatia"] = "HR", ["serbia"] = "RS",
        ["iceland"] = "IS", ["luxembourg"] = "LU", ["malta"] = "MT", ["cyprus"] = "CY",
        ["albania"] = "AL", ["uzbekistan"] = "UZ", ["pakistan"] = "PK",
    };

    /// <summary>Returns (ISO code, English name) or ("", "") when unknown.</summary>
    public static (string Code, string EnglishName) Parse(string? remarks)
    {
        if (string.IsNullOrWhiteSpace(remarks))
        {
            return ("", "");
        }

        // Flag emoji = two regional-indicator symbols U+1F1E6..U+1F1FF.
        for (var i = 0; i + 3 < remarks.Length; i++)
        {
            if (char.IsSurrogatePair(remarks, i) && char.IsSurrogatePair(remarks, i + 2))
            {
                var a = char.ConvertToUtf32(remarks, i);
                var b = char.ConvertToUtf32(remarks, i + 2);
                if (a is >= 0x1F1E6 and <= 0x1F1FF && b is >= 0x1F1E6 and <= 0x1F1FF)
                {
                    var code = $"{(char)('A' + a - 0x1F1E6)}{(char)('A' + b - 0x1F1E6)}";
                    return (code, Names.TryGetValue(code, out var fa) ? fa : code);
                }
            }
        }

        var lower = remarks.ToLowerInvariant();
        foreach (var (word, code) in Words)
        {
            if (lower.Contains(word))
            {
                return (code, Names.TryGetValue(code, out var fa) ? fa : code);
            }
        }

        // Standalone 2-letter code token, e.g. "DE-01", "[NL] server", "FI Helsinki".
        foreach (Match m in Regex.Matches(remarks, @"(?<![A-Za-z])([A-Z]{2})(?![A-Za-z])"))
        {
            var code = m.Groups[1].Value;
            if (Names.ContainsKey(code))
            {
                return (code, Names[code]);
            }
        }

        return ("", "");
    }
}

public class CountryBadgeConverter : IValueConverter
{
    public object Convert(object value, Type targetType, object parameter, CultureInfo culture)
    {
        var (code, _) = CountryInfo.Parse(value as string);
        return code.Length > 0 ? code : "V";
    }

    public object? ConvertBack(object value, Type targetType, object parameter, CultureInfo culture) => null;
}

public class PingTextConverter : IValueConverter
{
    public object Convert(object value, Type targetType, object parameter, CultureInfo culture)
    {
        var delay = value is int d ? d : 0;
        return delay > 0 ? $"{delay} ms" : "—";
    }

    public object? ConvertBack(object value, Type targetType, object parameter, CultureInfo culture) => null;
}
