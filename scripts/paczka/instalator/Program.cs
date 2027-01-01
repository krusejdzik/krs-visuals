// Okno instalatora. Samą pracę wykonuje Instalacja.cs.
using System;
using System.Collections.Concurrent;
using System.Collections.Generic;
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
using System.Windows.Shapes;
using Path = System.IO.Path;

namespace KrsVisuals
{
    public static class Program
    {
        /// <summary>
        /// Bez argumentów: okno. Do testów okno na innych folderach: --minecraft FOLDER --gra FOLDER [--obok], gdzie obok znaczy za brzegiem ekranu;
        /// bez okna:
        /// --cicho --minecraft FOLDER --gra FOLDER [--bez-przyspieszenia] [--bez-czatu] [--bez-kopii] [--komputer GB] [--odinstaluj] [--jezyk pl|en] [--log PLIK]; wynik w kodzie wyjścia, opis błędu w pliku.
        /// </summary>
        [STAThread]
        public static int Main(string[] args)
        {
            // The UI and the command-line installer both move mods and launcher profiles.
            bool only;
            using (new System.Threading.Mutex(false, "KRS-Visuals-instalator", out only))
                return args.Contains("--cicho") ? Quiet(args, only) : Windowed(args, only);
        }

        static string Busy { get { return Jezyk.T("Instalator jest już otwarty.", "The installer is already open."); } }

        // Keep the command-line path independent of WPF initialization.
        [System.Runtime.CompilerServices.MethodImpl(System.Runtime.CompilerServices.MethodImplOptions.NoInlining)]
        static int Windowed(string[] args, bool only)
        {
            if (!only)
            {
                MessageBox.Show(Busy, "KRS Visuals");
                return 1;
            }
            var app = new Application();
            app.DispatcherUnhandledException += (s, e) =>
            {
                MessageBox.Show(Jezyk.T("Coś poszło nie tak: ", "Something went wrong: ") + e.Exception.Message, "KRS Visuals");
                e.Handled = true;
            };
            string minecraft = Value(args, "--minecraft"), game = Value(args, "--gra");
            var work = minecraft != null && game != null ? new Instalacja(Path.GetFullPath(minecraft), Path.GetFullPath(game)) : Instalacja.Default();
            using (var files = new InstallerMedia())
            {
                var window = new Okno(work, files).Window;
                if (args.Contains("--obok"))
                {
                    window.WindowStartupLocation = WindowStartupLocation.Manual;
                    window.ShowActivated = window.ShowInTaskbar = false;
                    window.Left = SystemParameters.VirtualScreenLeft + SystemParameters.VirtualScreenWidth - 1; // jeden piksel na ekranie, inaczej WPF nie rysuje
                }
                return app.Run(window);
            }
        }

        static string Value(string[] args, string name)
        {
            int i = Array.IndexOf(args, name);
            return i >= 0 && i + 1 < args.Length ? args[i + 1] : null;
        }

        static int Quiet(string[] args, bool only)
        {
            string log = Value(args, "--log");
            try
            {
                if (!only) throw new Problem(Busy);
                string minecraft = Value(args, "--minecraft"), game = Value(args, "--gra");
                if (minecraft == null || game == null) throw new Problem("Podaj --minecraft i --gra");
                var work = new Instalacja(Path.GetFullPath(minecraft), Path.GetFullPath(game));
                string language = Value(args, "--jezyk");
                work.SetLanguage = language != null;
                Jezyk.Polski = language != "en";
                work.AddSpeed = !args.Contains("--bez-przyspieszenia");
                work.AddVoice = !args.Contains("--bez-czatu");
                string computer = Value(args, "--komputer");
                if (computer != null)
                {
                    double gb;
                    if (!double.TryParse(computer, System.Globalization.NumberStyles.Float, System.Globalization.CultureInfo.InvariantCulture, out gb)
                        || double.IsNaN(gb) || double.IsInfinity(gb) || gb < 0)
                        throw new Problem(Jezyk.T("Nieprawidłowa ilość pamięci.", "Invalid memory size."));
                    work.Computer = gb;
                }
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

    /// <summary>WPF opens fonts and video by path. Never reuse files from an earlier process.</summary>
    internal sealed class InstallerMedia : IDisposable
    {
        readonly List<string> files = new List<string>();
        string folder;

        public string Extract(string name)
        {
            if (name != "poppins_medium.ttf" && name != "poppins_semibold.ttf" && name != "film.mp4") return null;
            try
            {
                if (folder == null)
                {
                    string path = Path.Combine(Path.GetTempPath(), "krs-visuals-" + Guid.NewGuid().ToString("N"));
                    if (Directory.Exists(path)) return null;
                    Directory.CreateDirectory(path);
                    folder = path;
                }
                if ((File.GetAttributes(folder) & FileAttributes.ReparsePoint) != 0) return null;
                string file = Path.Combine(folder, name);
                using (var source = Instalacja.Resource(name))
                using (var output = new FileStream(file, FileMode.CreateNew, FileAccess.Write, FileShare.None))
                {
                    files.Add(file);
                    source.CopyTo(output);
                }
                return file;
            }
            catch (IOException) { return null; }
            catch (UnauthorizedAccessException) { return null; }
        }

        public void Dispose()
        {
            if (folder == null) return;
            try
            {
                if ((File.GetAttributes(folder) & FileAttributes.ReparsePoint) != 0) return;
                foreach (var file in files)
                {
                    try { File.Delete(file); }
                    catch (IOException) { }
                    catch (UnauthorizedAccessException) { }
                }
                Directory.Delete(folder, false);
            }
            catch (IOException) { }
            catch (UnauthorizedAccessException) { }
        }
    }

    class Okno
    {
        public readonly Window Window;
        readonly Instalacja work;
        readonly TextBlock heading, body;
        readonly Button go, second;
        readonly CheckBox speed, voice, copy;
        readonly FrameworkElement options, track, progress, badge, root;
        readonly Border fill;
        readonly TextBlock detail, percent;
        readonly StackPanel page, steps;
        readonly Rectangle ghost;
        readonly FrameworkElement languages;
        readonly Button polish, english;
        readonly Pokaz film;
        readonly TranslateTransform flow;
        readonly List<Krok> rows = new List<Krok>();
        Action onGo, onSecond;
        bool busy;

        public Okno(Instalacja work, InstallerMedia files)
        {
            this.work = work;
            using (var s = Instalacja.Resource("Okno.xaml")) Window = (Window)XamlReader.Load(s);
            Window.FontFamily = Poppins(files);
            heading = Find<TextBlock>("Heading");
            body = Find<TextBlock>("Body");
            go = Find<Button>("Go");
            second = Find<Button>("Second");
            speed = Find<CheckBox>("SpeedBox");
            voice = Find<CheckBox>("VoiceBox");
            copy = Find<CheckBox>("CopyBox");
            options = Find<FrameworkElement>("Options");
            track = Find<FrameworkElement>("Track");
            fill = Find<Border>("Fill");
            progress = Find<FrameworkElement>("Work");
            badge = Find<FrameworkElement>("Badge");
            root = Find<FrameworkElement>("Root");
            detail = Find<TextBlock>("Detail");
            percent = Find<TextBlock>("Percent");
            page = Find<StackPanel>("Page");
            steps = Find<StackPanel>("Steps");
            ghost = Find<Rectangle>("Ghost");
            flow = Find<TranslateTransform>("Flow");
            heading.FontWeight = go.FontWeight = FontWeights.SemiBold;
            Find<Image>("Picture").Source = Picture("tlo.jpg");
            Find<Image>("Logo").Source = Picture("logo.png");
            Window.Icon = Picture("ikona.png");
            Find<FrameworkElement>("Bar").MouseLeftButtonDown += (s, e) => Window.DragMove();
            Find<Button>("Small").Click += (s, e) => Window.WindowState = WindowState.Minimized;
            Find<Button>("Quit").Click += (s, e) => Leave();
            Window.Closing += (s, e) => e.Cancel = busy;
            Window.KeyDown += (s, e) => { if (e.Key == Key.Escape) Leave(); };
            go.Click += (s, e) => onGo();
            second.Click += (s, e) => onSecond();
            if (Ruch.On)
                Find<TranslateTransform>("Drift").BeginAnimation(TranslateTransform.YProperty, new DoubleAnimation(-7, 7, TimeSpan.FromSeconds(7))
                {
                    AutoReverse = true,
                    RepeatBehavior = RepeatBehavior.Forever,
                    EasingFunction = new SineEase { EasingMode = EasingMode.EaseInOut }
                });
            film = new Pokaz(Window, files.Extract("film.mp4"));
            languages = Find<FrameworkElement>("Languages");
            polish = Find<Button>("Polish");
            english = Find<Button>("English");
            polish.Click += (s, e) => Speak(true);
            english.Click += (s, e) => Speak(false);
            work.SetLanguage = true;
            Jezyk.Polski = work.ChosenPolish ?? Jezyk.Polski;
            Words();
            Start();
            Window.Loaded += (s, e) =>
            {
                Ruch.Fade(root, 0, 1, 0.35);
                Ruch.Scale(root.RenderTransform, 0.95, 1, 0.5, new CubicEase());
                Enter(0.12);
            };
        }

        void Leave()
        {
            if (busy) return;
            if (!Ruch.On) { Window.Close(); return; }
            var a = new DoubleAnimation(0, TimeSpan.FromSeconds(0.16));
            a.Completed += (s, e) => Window.Close();
            root.BeginAnimation(UIElement.OpacityProperty, a);
            Ruch.Scale(root.RenderTransform, 1, 0.97, 0.16);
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

        static FontFamily Poppins(InstallerMedia files)
        {
            string medium = files.Extract("poppins_medium.ttf"), bold = files.Extract("poppins_semibold.ttf");
            if (medium == null || bold == null) return new FontFamily("Segoe UI");
            return new FontFamily(new Uri(Path.GetDirectoryName(medium) + "\\"), "./#Poppins, Segoe UI");
        }

        static Visibility Seen(bool yes)
        {
            return yes ? Visibility.Visible : Visibility.Collapsed;
        }

        void Show(string title, string text, string main, Action onMain, string other, Action onOther, bool choices = false, List<string> plan = null, bool ready = false)
        {
            FloatAway();
            languages.Visibility = Seen(choices); // tylko na pierwszej stronie
            heading.Text = title;
            body.Text = text;
            body.Visibility = Seen(text != null);
            options.Visibility = Seen(choices);
            progress.Visibility = Seen(plan != null);
            badge.Visibility = Seen(ready);
            rows.Clear();
            steps.Children.Clear();
            if (plan != null)
            {
                fill.BeginAnimation(FrameworkElement.WidthProperty, null);
                fill.Width = 0;
                detail.Text = percent.Text = "";
                foreach (string s in plan) rows.Add(new Krok(s));
                foreach (var row in rows) steps.Children.Add(row.View);
            }
            if (Ruch.On)
                flow.BeginAnimation(TranslateTransform.XProperty, plan == null ? null : new DoubleAnimation(0, 180, TimeSpan.FromSeconds(1.3)) { RepeatBehavior = RepeatBehavior.Forever });
            go.Visibility = Seen(main != null);
            go.Content = main;
            onGo = onMain;
            second.Visibility = Seen(other != null);
            second.Content = other;
            onSecond = onOther;
            Enter(0.06);
            if (!ready) return;
            Ruch.Scale(badge.RenderTransform, 0, 1, 0.5, new BackEase { Amplitude = 0.6 });
            Ruch.Draw(Find<Shape>("BadgeTick"), 7, 0.3, 0.35);
        }

        /// <summary>Poprzednia treść odpływa jako obrazek, a w jej miejsce wchodzi nowa.</summary>
        void FloatAway()
        {
            if (!Ruch.On || page.ActualWidth < 1 || page.ActualHeight < 1) return;
            var source = PresentationSource.FromVisual(page);
            double scale = source == null ? 1 : source.CompositionTarget.TransformToDevice.M11;
            var area = new Rect(0, 0, page.ActualWidth, page.ActualHeight);
            var visual = new DrawingVisual();
            using (var d = visual.RenderOpen())
                d.DrawRectangle(new VisualBrush(page) { Stretch = Stretch.None, ViewboxUnits = BrushMappingMode.Absolute, Viewbox = area }, null, area);
            var picture = new RenderTargetBitmap((int)Math.Ceiling(area.Width * scale), (int)Math.Ceiling(area.Height * scale), 96 * scale, 96 * scale, PixelFormats.Pbgra32);
            picture.Render(visual);
            ghost.Width = area.Width;
            ghost.Height = area.Height;
            ghost.Fill = new ImageBrush(picture);
            ghost.RenderTransform = new TranslateTransform();
            Ruch.Fade(ghost, 1, 0, 0.16);
            Ruch.To(ghost.RenderTransform, TranslateTransform.XProperty, 0, -22, 0.18, 0, new CubicEase { EasingMode = EasingMode.EaseIn });
        }

        /// <summary>Części strony wchodzą jedna po drugiej.</summary>
        void Enter(double wait)
        {
            if (!Ruch.On) return;
            foreach (FrameworkElement e in page.Children)
            {
                if (e.Visibility != Visibility.Visible) continue;
                e.RenderTransform = new TranslateTransform();
                Ruch.Fade(e, 0, 1, 0.3, wait);
                Ruch.To(e.RenderTransform, TranslateTransform.YProperty, 18, 0, 0.45, wait, new CubicEase());
                wait += 0.06;
            }
        }

        /// <summary>Napisy, które nie należą do żadnej strony.</summary>
        void Words()
        {
            Find<TextBlock>("Foot").Text = Instalacja.ModVersion + Jezyk.T("  ·  Nieoficjalny projekt, niezwiązany z Mojang ani Microsoft", "  ·  Unofficial project, not affiliated with Mojang or Microsoft");
            Find<TextBlock>("SpeedName").Text = Jezyk.T("Dodaj mody na płynność", "Add performance mods");
            Find<TextBlock>("SpeedText").Text = "Sodium, Lithium, FerriteCore, ImmediatelyFast";
            Find<TextBlock>("VoiceName").Text = Jezyk.T("Dodaj czat głosowy", "Add voice chat");
            Find<TextBlock>("VoiceText").Text = Jezyk.T("Simple Voice Chat, autor: henkelmax", "Simple Voice Chat by henkelmax");
            Find<TextBlock>("CopyName").Text = Jezyk.T("Skopiuj serwery i ustawienia", "Copy servers and settings");
            Find<TextBlock>("CopyText").Text = Jezyk.T("Ze zwykłego Minecrafta", "From your regular Minecraft");
            foreach (var b in new[] { Find<Button>("Small"), Find<Button>("Quit") })
            {
                string name = b.Name == "Small" ? Jezyk.T("Zmniejsz", "Minimize") : Jezyk.T("Zamknij", "Close");
                b.ToolTip = name;
                System.Windows.Automation.AutomationProperties.SetName(b, name);
            }
            polish.Tag = Jezyk.Polski ? "on" : null;
            english.Tag = Jezyk.Polski ? null : "on";
            film.Words();
        }

        void Speak(bool toPolish)
        {
            if (Jezyk.Polski == toPolish) return;
            Jezyk.Polski = toPolish;
            Words();
            Start();
        }

        void Start()
        {
            copy.Visibility = Seen(work.CanCopy);
            if (work.Installed)
            {
                speed.IsChecked = work.HasSpeed;
                voice.IsChecked = work.HasVoice;
                Show(Jezyk.T("KRS Visuals już tu jest", "KRS Visuals is already here"), string.Format(Jezyk.T("Zainstaluję wersję {0}. Twoje światy, ustawienia i dołożone mody zostają.", "This will install version {0}. Your worlds, settings and added mods stay."), Instalacja.ModVersion),
                    Jezyk.T("Zaktualizuj", "Update"), Install, Jezyk.T("Odinstaluj", "Uninstall"), AskRemove, true);
            }
            else
                Show(Jezyk.T("Dodaj KRS Visuals", "Add KRS Visuals"), string.Format(Jezyk.T("„{0}” pojawi się w launcherze Minecrafta, na liście obok Graj. Twoje inne wersje zostają bez zmian.",
                    "“{0}” will appear in the Minecraft Launcher, in the list next to Play. Your other versions stay as they are."), Instalacja.Id),
                    Jezyk.T("Zainstaluj", "Install"), Install, null, null, true);
        }

        void Install()
        {
            work.AddSpeed = speed.IsChecked == true;
            work.AddVoice = voice.IsChecked == true;
            work.CopySettings = copy.IsChecked == true;
            WithLauncherClosed(() => Run(Jezyk.T("Instaluję", "Installing"), work.Plan(false), work.Install, () => Show(Jezyk.T("Gotowe!", "All done!"),
                Jezyk.T("W launcherze wybierz „KRS Visuals” obok przycisku Graj. Launcher zapyta o zmodyfikowaną wersję, bo tak robi przy każdym modzie: kliknij Graj.\n\nW grze prawy Shift otwiera menu efektów.",
                    "In the launcher, pick “KRS Visuals” next to the Play button. The launcher will warn you about a modified version, as it does with every mod: click Play.\n\nIn the game, Right Shift opens the effects menu."),
                Jezyk.T("Otwórz launcher", "Open the launcher"), Launch, Jezyk.T("Zamknij", "Close"), Leave, false, null, true)));
        }

        void AskRemove()
        {
            Show(Jezyk.T("Odinstalować KRS Visuals?", "Uninstall KRS Visuals?"), Jezyk.T("Zniknie z listy w launcherze. Światy i ustawienia zostaną w folderze %appdata%\\KRS Visuals.", "It will disappear from the launcher. Your worlds and settings will stay in %appdata%\\KRS Visuals."), Jezyk.T("Odinstaluj", "Uninstall"),
                () => WithLauncherClosed(() => Run(Jezyk.T("Odinstalowuję", "Uninstalling"), work.Plan(true), work.Uninstall,
                    () => Show(Jezyk.T("Odinstalowane", "Uninstalled"), Jezyk.T("Twoje inne wersje Minecrafta działają jak wcześniej.", "Your other Minecraft versions work as before."), Jezyk.T("Zamknij", "Close"), Leave, null, null, false, null, true))),
                Jezyk.T("Wróć", "Back"), Start);
        }

        void Launch()
        {
            if (Instalacja.OpenLauncher()) Leave();
            else body.Text = Jezyk.T("Nie udało się otworzyć launchera. Włącz go sam i wybierz „KRS Visuals” obok przycisku Graj.", "Could not open the launcher. Open it yourself and pick “KRS Visuals” next to the Play button.");
        }

        /// <summary>Otwarty launcher nadpisałby swoją listę przy zamykaniu.</summary>
        void WithLauncherClosed(Action next, bool again = false)
        {
            if (Instalacja.Launchers().Count == 0) { next(); return; }
            Show(Jezyk.T("Zamknij launcher", "Close the launcher"), again ? Jezyk.T("Launcher nadal działa. Zamknij go ręcznie, także przy zegarze, i spróbuj ponownie.", "The launcher is still running. Close it yourself, also near the clock, and try again.")
                : Jezyk.T("Launcher Minecrafta jest otwarty. Trzeba go zamknąć, żeby zobaczył zmianę.", "The Minecraft Launcher is open. It has to be closed to notice the change."), again ? Jezyk.T("Spróbuj ponownie", "Try again") : Jezyk.T("Zamknij go i kontynuuj", "Close it and continue"), async () =>
            {
                Show(Jezyk.T("Jeszcze chwila", "One moment"), null, null, null, null, null, false, new List<string> { Jezyk.T("Zamykam launcher", "Closing the launcher") });
                Say(Jezyk.T("Zamykam launcher", "Closing the launcher"), Jezyk.T("Czekam, aż zapisze swoją listę", "Waiting until it saves its list"), 0.5);
                bool closed = false;
                busy = true;
                try { closed = await Task.Run(() => Instalacja.CloseLauncher()); }
                catch (Exception) { } // niżej prośba o ręczne zamknięcie
                busy = false;
                if (closed) next(); else WithLauncherClosed(next, true);
            }, Jezyk.T("Wróć", "Back"), Start);
        }

        /// <summary>Zaznacza krok, który właśnie trwa.</summary>
        void Say(string step, string text, double part)
        {
            int at = rows.FindIndex(r => r.Name == step);
            if (at < 0) return;
            for (int i = 0; i < rows.Count; i++) rows[i].Set(i < at ? 2 : i == at ? 1 : 0);
            detail.Text = text;
            Bar((at + part) / rows.Count);
        }

        void Bar(double p)
        {
            percent.Text = Math.Round(p * 100) + "%";
            Window.UpdateLayout();
            if (Ruch.On) Ruch.To(fill, FrameworkElement.WidthProperty, null, p * track.ActualWidth, 0.4, 0, new CubicEase());
            else fill.Width = p * track.ActualWidth;
        }

        /// <summary>
        /// Praca trwa ułamek sekundy, więc jej wiadomości czekają w kolejce, a okno pokazuje je w tempie, w którym da się je przeczytać.
        /// Każda trafia na ekran dopiero wtedy, gdy dana rzecz naprawdę się zaczęła.
        /// </summary>
        async void Run(string title, List<string> plan, Action what, Action done)
        {
            Show(title, null, null, null, null, null, false, plan);
            var news = new ConcurrentQueue<Tuple<string, string, double>>();
            work.Tell = (step, text, part) => news.Enqueue(Tuple.Create(step, text, part));
            busy = true;
            Exception wrong = null;
            try
            {
                var job = Task.Run(what);
                if (Ruch.On) await Task.Delay(350);
                while (!job.IsFaulted && (!job.IsCompleted || !news.IsEmpty))
                {
                    Tuple<string, string, double> n;
                    if (!news.TryDequeue(out n)) { await Task.Delay(30); continue; }
                    Say(n.Item1, n.Item2, n.Item3);
                    await Task.Delay(430);
                }
                await job;
                foreach (var row in rows) row.Set(2);
                detail.Text = Jezyk.T("Wszystko na miejscu", "Everything is in place");
                Bar(1);
                await Task.Delay(850); // ostatni znaczek i pasek do końca
            }
            catch (Exception e) { wrong = e; }
            busy = false;
            if (wrong == null) done();
            else Show(Jezyk.T("Nie udało się", "That did not work"), wrong is Problem ? wrong.Message : Jezyk.T("Błąd: ", "Error: ") + wrong.Message, Jezyk.T("Spróbuj ponownie", "Try again"), Start, Jezyk.T("Zamknij", "Close"), Leave);
        }
    }
}
