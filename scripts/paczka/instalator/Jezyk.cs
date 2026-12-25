// Język instalatora i moda: polski albo angielski.
using System.Globalization;

namespace KrsVisuals
{
    static class Jezyk
    {
        /// <summary>Na początku język Windowsa; wybór trafia też do gry.</summary>
        public static bool Polski = CultureInfo.CurrentUICulture.TwoLetterISOLanguageName == "pl";

        public static string T(string pl, string en)
        {
            return Polski ? pl : en;
        }
    }
}
