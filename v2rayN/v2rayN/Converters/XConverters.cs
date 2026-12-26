using System.Text.RegularExpressions;

namespace v2rayN.Converters;

/// <summary>
/// v2rayNG X: derive a country code + Persian country name from a server remark.
/// Windows does not render flag emoji, so the UI shows the ISO code badge instead.
/// </summary>
public static class CountryInfo
{
    private static readonly Dictionary<string, string> Names = new(StringComparer.OrdinalIgnoreCase)
    {
        ["DE"] = "آلمان", ["NL"] = "هلند", ["FI"] = "فنلاند", ["TR"] = "ترکیه",
        ["AE"] = "امارات", ["US"] = "آمریکا", ["GB"] = "انگلستان", ["UK"] = "انگلستان",
        ["FR"] = "فرانسه", ["SE"] = "سوئد", ["PL"] = "لهستان", ["AT"] = "اتریش",
        ["CH"] = "سوئیس", ["SG"] = "سنگاپور", ["JP"] = "ژاپن", ["HK"] = "هنگ‌کنگ",
        ["IR"] = "ایران", ["CA"] = "کانادا", ["AU"] = "استرالیا", ["IT"] = "ایتالیا",
        ["ES"] = "اسپانیا", ["NO"] = "نروژ", ["DK"] = "دانمارک", ["BE"] = "بلژیک",
        ["CZ"] = "چک", ["RO"] = "رومانی", ["BG"] = "بلغارستان", ["HU"] = "مجارستان",
        ["IE"] = "ایرلند", ["PT"] = "پرتغال", ["GR"] = "یونان", ["UA"] = "اوکراین",
        ["RU"] = "روسیه", ["KZ"] = "قزاقستان", ["AM"] = "ارمنستان", ["GE"] = "گرجستان",
        ["AZ"] = "آذربایجان", ["IQ"] = "عراق", ["QA"] = "قطر", ["KW"] = "کویت",
        ["OM"] = "عمان", ["BH"] = "بحرین", ["IN"] = "هند", ["KR"] = "کره جنوبی",
        ["TW"] = "تایوان", ["MY"] = "مالزی", ["TH"] = "تایلند", ["VN"] = "ویتنام",
        ["ID"] = "اندونزی", ["BR"] = "برزیل", ["MX"] = "مکزیک", ["AR"] = "آرژانتین",
        ["ZA"] = "آفریقای جنوبی", ["IL"] = "اسرائیل", ["EG"] = "مصر", ["LT"] = "لیتوانی",
        ["LV"] = "لتونی", ["EE"] = "استونی", ["SK"] = "اسلواکی", ["HR"] = "کرواسی",
        ["RS"] = "صربستان", ["MD"] = "مولداوی", ["IS"] = "ایسلند", ["LU"] = "لوکزامبورگ",
        ["MT"] = "مالت", ["CY"] = "قبرس", ["AL"] = "آلبانی", ["ME"] = "مونته‌نگرو",
        ["MK"] = "مقدونیه", ["BA"] = "بوسنی", ["SI"] = "اسلوونی", ["NZ"] = "نیوزیلند",
        ["CL"] = "شیلی", ["CO"] = "کلمبیا", ["PE"] = "پرو", ["NG"] = "نیجریه",
        ["KE"] = "کنیا", ["PK"] = "پاکستان", ["BD"] = "بنگلادش", ["LK"] = "سری‌لانکا",
        ["NP"] = "نپال", ["UZ"] = "ازبکستان", ["KG"] = "قرقیزستان", ["TJ"] = "تاجیکستان",
        ["TM"] = "ترکمنستان", ["AF"] = "افغانستان", ["SA"] = "عربستان", ["JO"] = "اردن",
        ["LB"] = "لبنان", ["SY"] = "سوریه",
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

    /// <summary>Returns (ISO code, Persian name) or ("", "") when unknown.</summary>
    public static (string Code, string PersianName) Parse(string? remarks)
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
