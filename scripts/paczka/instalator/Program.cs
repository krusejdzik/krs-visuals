// Okno instalatora. Samą pracę wykonuje Instalacja.cs.
using System;
using System.IO;
using System.Linq;
using System.Threading.Tasks;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Markup;
using System.Windows.Media;
using System.Windows.Media.Animation;
using System.Windows.Media.Imaging;

namespace KrsVisuals
{
    public static class Program
    {
        /// <summary>
        /// Bez argumentów: okno. Do testów:
        /// --cicho --minecraft FOLDER --gra FOLDER [--bez-sodium] [--bez-kopii] [--odinstaluj] [--log PLIK]; wynik w kodzie wyjścia, opis błędu w pliku.
        /// </summary>
        [STAThread]
        public static int Main(string[] args)
        {
            if (args.Contains("--cicho")) return Quiet(args);
            var app = new Application();
            app.DispatcherUnhandledException += (s, e) =>
            {
                MessageBox.Show("Coś poszło nie tak: " + e.Exception.Message, "KRS Visuals");
                e.Handled = true;
            };
            return app.Run(new Okno(Instalacja.Default()).Window);
        }

        static string Value(string[] args, string name)
        {
            int i = Array.IndexOf(args, name);
            return i >= 0 && i + 1 < args.Length ? args[i + 1] : null;
        }

        static int Quiet(string[] args)
        {
            string log = Value(args, "--log");
            try
            {
                string minecraft = Value(args, "--minecraft"), game = Value(args, "--gra");
                if (minecraft == null || game == null) throw new Problem("Podaj --minecraft i --gra");
                var work = new Instalacja(Path.GetFullPath(minecraft), Path.GetFullPath(game));
                work.AddSodium = !args.Contains("--bez-sodium");
                work.CopySettings = !args.Contains("--bez-kopii");
                if (args.Contains("--odinstaluj")) work.Uninstall();
                else work.Install();
                return 0;
            }
            catch (Exception e)
            {
                if (log != null) File.WriteAllText(log, e is Problem ? e.Message : e.ToString());
                return 1;
            }
        }
    }

    class Okno
    {
        public readonly Window Window;
        readonly Instalacja work;
        readonly TextBlock heading, body;
        readonly Button go, second;
        readonly CheckBox sodium, copy;
        readonly FrameworkElement options, track;
        readonly Border fill;
        Action onGo, onSecond;
        bool busy;

        public Okno(Instalacja work)
        {
            this.work = work;
            using (var s = Instalacja.Resource("Okno.xaml")) Window = (Window)XamlReader.Load(s);
            Window.FontFamily = Poppins();
            heading = Find<TextBlock>("Heading");
            body = Find<TextBlock>("Body");
            go = Find<Button>("Go");
            second = Find<Button>("Second");
            sodium = Find<CheckBox>("SodiumBox");
            copy = Find<CheckBox>("CopyBox");
            options = Find<FrameworkElement>("Options");
            track = Find<FrameworkElement>("Track");
            fill = Find<Border>("Fill");
            heading.FontWeight = go.FontWeight = FontWeights.SemiBold;
            Find<TextBlock>("Foot").Text = Instalacja.ModVersion + "  ·  Nieoficjalny projekt, niezwiązany z Mojang ani Microsoft";
            Find<Image>("Picture").Source = Picture("tlo.jpg");
            Find<Image>("Logo").Source = Picture("logo.png");
            Window.Icon = Picture("ikona.png");
            Find<FrameworkElement>("Bar").MouseLeftButtonDown += (s, e) => Window.DragMove();
            Find<Button>("Small").Click += (s, e) => Window.WindowState = WindowState.Minimized;
            Find<Button>("Quit").Click += (s, e) => Window.Close();
            Window.Closing += (s, e) => e.Cancel = busy;
            Window.KeyDown += (s, e) => { if (e.Key == Key.Escape) Window.Close(); };
            go.Click += (s, e) => onGo();
            second.Click += (s, e) => onSecond();
            if (SystemParameters.ClientAreaAnimation)
                Find<TranslateTransform>("Drift").BeginAnimation(TranslateTransform.YProperty, new DoubleAnimation(-7, 7, TimeSpan.FromSeconds(7))
                {
                    AutoReverse = true,
                    RepeatBehavior = RepeatBehavior.Forever,
                    EasingFunction = new SineEase { EasingMode = EasingMode.EaseInOut }
                });
            Start();
        }

        T Find<T>(string name) where T : class
        {
            return (T)Window.FindName(name);
        }

        static BitmapSource Picture(string name)
        {
            var b = new BitmapImage();
            b.BeginInit();
            b.CacheOption = BitmapCacheOption.OnLoad;
            b.StreamSource = Instalacja.Resource(name);
            b.EndInit();
            b.Freeze();
            return b;
        }

        /// <summary>WPF czyta czcionki tylko z plików, więc trafiają do folderu tymczasowego.</summary>
        static FontFamily Poppins()
        {
            try
            {
                string dir = Path.Combine(Path.GetTempPath(), "krs-visuals-czcionki");
                Directory.CreateDirectory(dir);
                foreach (string n in new[] { "poppins_medium.ttf", "poppins_semibold.ttf" })
                {
                    string f = Path.Combine(dir, n);
                    using (var s = Instalacja.Resource(n))
                    {
                        if (File.Exists(f) && new FileInfo(f).Length == s.Length) continue;
                        using (var o = File.Create(f)) s.CopyTo(o);
                    }
                }
                return new FontFamily(new Uri(dir + "\\"), "./#Poppins, Segoe UI");
            }
            catch (IOException) { return new FontFamily("Segoe UI"); }
            catch (UnauthorizedAccessException) { return new FontFamily("Segoe UI"); }
        }

        static Visibility Seen(bool yes)
        {
            return yes ? Visibility.Visible : Visibility.Collapsed;
        }

        void Show(string title, string text, string main, Action onMain, string other, Action onOther, bool choices = false, bool bar = false)
        {
            heading.Text = title;
            body.Text = text;
            options.Visibility = Seen(choices);
            track.Visibility = Seen(bar);
            go.Visibility = Seen(main != null);
            go.Content = main;
            onGo = onMain;
            second.Visibility = Seen(other != null);
            second.Content = other;
            onSecond = onOther;
        }

        void Start()
        {
            copy.Visibility = Seen(work.CanCopy);
            if (work.Installed)
            {
                sodium.IsChecked = work.HasSodium;
                Show("KRS Visuals już tu jest", "Zainstaluję wersję " + Instalacja.ModVersion + ". Twoje światy, ustawienia i dołożone mody zostają.",
                    "Zaktualizuj", Install, "Odinstaluj", AskRemove, true);
            }
            else
                Show("Dodaj KRS Visuals", "„" + Instalacja.Id + "” pojawi się w launcherze Minecrafta, na liście obok Graj. Twoje inne wersje zostają bez zmian.",
                    "Zainstaluj", Install, null, null, true);
        }

        void Install()
        {
            work.AddSodium = sodium.IsChecked == true;
            work.CopySettings = copy.IsChecked == true;
            WithLauncherClosed(() => Run("Instaluję", work.Install, () => Show("Gotowe!",
                "W launcherze wybierz „KRS Visuals” obok przycisku Graj. Launcher zapyta o zmodyfikowaną wersję, bo tak robi przy każdym modzie: kliknij Graj.\n\nW grze prawy Shift otwiera menu efektów.",
                "Otwórz launcher", Launch, "Zamknij", Window.Close)));
        }

        void AskRemove()
        {
            Show("Odinstalować KRS Visuals?", "Zniknie z listy w launcherze. Światy i ustawienia zostaną w folderze %appdata%\\KRS Visuals.", "Odinstaluj",
                () => WithLauncherClosed(() => Run("Odinstalowuję", work.Uninstall,
                    () => Show("Odinstalowane", "Twoje inne wersje Minecrafta działają jak wcześniej.", "Zamknij", Window.Close, null, null))),
                "Wróć", Start);
        }

        void Launch()
        {
            if (Instalacja.OpenLauncher()) Window.Close();
            else body.Text = "Nie udało się otworzyć launchera. Włącz go sam i wybierz „KRS Visuals” obok przycisku Graj.";
        }

        /// <summary>Otwarty launcher nadpisałby swoją listę przy zamykaniu.</summary>
        void WithLauncherClosed(Action next, bool again = false)
        {
            if (Instalacja.Launchers().Count == 0) { next(); return; }
            Show("Zamknij launcher", again ? "Launcher nadal działa. Zamknij go ręcznie, także przy zegarze, i spróbuj ponownie."
                : "Launcher Minecrafta jest otwarty. Trzeba go zamknąć, żeby zobaczył zmianę.", again ? "Spróbuj ponownie" : "Zamknij go i kontynuuj", async () =>
            {
                Show("Zamykam launcher", "To potrwa chwilę.", null, null, null, null);
                bool closed = await Task.Run(() => Instalacja.CloseLauncher());
                if (closed) next(); else WithLauncherClosed(next, true);
            }, "Wróć", Start);
        }

        async void Run(string title, Action what, Action done)
        {
            Show(title, "To potrwa kilka sekund.", null, null, null, null, false, true);
            fill.BeginAnimation(FrameworkElement.WidthProperty, null);
            fill.Width = 0;
            work.Progress = p => Window.Dispatcher.BeginInvoke(new Action(() => fill.BeginAnimation(FrameworkElement.WidthProperty,
                new DoubleAnimation(p * track.ActualWidth, TimeSpan.FromSeconds(0.35)) { EasingFunction = new CubicEase() })));
            busy = true;
            Exception wrong = null;
            try
            {
                await Task.Run(what);
                await Task.Delay(450); // żeby pasek zdążył dojść do końca
            }
            catch (Exception e) { wrong = e; }
            busy = false;
            if (wrong == null) done();
            else Show("Nie udało się", wrong is Problem ? wrong.Message : "Błąd: " + wrong.Message, "Spróbuj ponownie", Start, "Zamknij", Window.Close);
        }
    }
}
