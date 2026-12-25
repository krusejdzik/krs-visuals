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
            string minecraft = Value(args, "--minecraft"), game = Value(args, "--gra");
            var window = new Okno(minecraft != null && game != null ? new Instalacja(Path.GetFullPath(minecraft), Path.GetFullPath(game)) : Instalacja.Default()).Window;
            if (args.Contains("--obok"))
            {
                window.WindowStartupLocation = WindowStartupLocation.Manual;
                window.ShowActivated = window.ShowInTaskbar = false;
                window.Left = SystemParameters.VirtualScreenLeft + SystemParameters.VirtualScreenWidth - 1; // jeden piksel na ekranie, inaczej WPF nie rysuje
            }
            // dwie kopie naraz mogłyby sobie nawzajem usunąć przekładane mody gracza
            bool only;
            using (new System.Threading.Mutex(true, "KRS-Visuals-instalator", out only))
            {
                if (only || minecraft != null) return app.Run(window);
                MessageBox.Show("Instalator jest już otwarty.", "KRS Visuals");
                return 1;
            }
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
        readonly FrameworkElement options, track, progress, badge, root;
        readonly Border fill;
        readonly TextBlock detail, percent;
        readonly StackPanel page, steps;
        readonly Rectangle ghost;
        readonly TranslateTransform flow;
        readonly List<Krok> rows = new List<Krok>();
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
            Find<TextBlock>("Foot").Text = Instalacja.ModVersion + "  ·  Nieoficjalny projekt, niezwiązany z Mojang ani Microsoft";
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
            new Pokaz(Window, OnDisk("film.mp4"));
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

        /// <summary>WPF czyta czcionki i filmy tylko z plików, więc trafiają do folderu tymczasowego. Gdy się nie da: null.</summary>
        static string OnDisk(string name)
        {
            try
            {
                string dir = Path.Combine(Path.GetTempPath(), "krs-visuals-instalator"), f = Path.Combine(dir, name);
                Directory.CreateDirectory(dir);
                using (var s = Instalacja.Resource(name))
                {
                    if (File.Exists(f) && new FileInfo(f).Length == s.Length) return f;
                    using (var o = File.Create(f)) s.CopyTo(o);
                }
                return f;
            }
            catch (IOException) { return null; }
            catch (UnauthorizedAccessException) { return null; }
        }

        static FontFamily Poppins()
        {
            string medium = OnDisk("poppins_medium.ttf"), bold = OnDisk("poppins_semibold.ttf");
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
            WithLauncherClosed(() => Run("Instaluję", work.Plan(false), work.Install, () => Show("Gotowe!",
                "W launcherze wybierz „KRS Visuals” obok przycisku Graj. Launcher zapyta o zmodyfikowaną wersję, bo tak robi przy każdym modzie: kliknij Graj.\n\nW grze prawy Shift otwiera menu efektów.",
                "Otwórz launcher", Launch, "Zamknij", Leave, false, null, true)));
        }

        void AskRemove()
        {
            Show("Odinstalować KRS Visuals?", "Zniknie z listy w launcherze. Światy i ustawienia zostaną w folderze %appdata%\\KRS Visuals.", "Odinstaluj",
                () => WithLauncherClosed(() => Run("Odinstalowuję", work.Plan(true), work.Uninstall,
                    () => Show("Odinstalowane", "Twoje inne wersje Minecrafta działają jak wcześniej.", "Zamknij", Leave, null, null, false, null, true))),
                "Wróć", Start);
        }

        void Launch()
        {
            if (Instalacja.OpenLauncher()) Leave();
            else body.Text = "Nie udało się otworzyć launchera. Włącz go sam i wybierz „KRS Visuals” obok przycisku Graj.";
        }

        /// <summary>Otwarty launcher nadpisałby swoją listę przy zamykaniu.</summary>
        void WithLauncherClosed(Action next, bool again = false)
        {
            if (Instalacja.Launchers().Count == 0) { next(); return; }
            Show("Zamknij launcher", again ? "Launcher nadal działa. Zamknij go ręcznie, także przy zegarze, i spróbuj ponownie."
                : "Launcher Minecrafta jest otwarty. Trzeba go zamknąć, żeby zobaczył zmianę.", again ? "Spróbuj ponownie" : "Zamknij go i kontynuuj", async () =>
            {
                Show("Jeszcze chwila", null, null, null, null, null, false, new List<string> { "Zamykam launcher" });
                Say("Zamykam launcher", "Czekam, aż zapisze swoją listę", 0.5);
                bool closed = false;
                busy = true;
                try { closed = await Task.Run(() => Instalacja.CloseLauncher()); }
                catch (Exception) { } // niżej prośba o ręczne zamknięcie
                busy = false;
                if (closed) next(); else WithLauncherClosed(next, true);
            }, "Wróć", Start);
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
                detail.Text = "Wszystko na miejscu";
                Bar(1);
                await Task.Delay(850); // ostatni znaczek i pasek do końca
            }
            catch (Exception e) { wrong = e; }
            busy = false;
            if (wrong == null) done();
            else Show("Nie udało się", wrong is Problem ? wrong.Message : "Błąd: " + wrong.Message, "Spróbuj ponownie", Start, "Zamknij", Leave);
        }
    }
}
