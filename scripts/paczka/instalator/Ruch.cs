// Ruch w oknie instalatora: krótkie animacje, wiersz z krokiem i film z efektami moda.
using System;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
using System.Windows.Media.Animation;
using System.Windows.Shapes;

namespace KrsVisuals
{
    static class Ruch
    {
        /// <summary>Kto wyłączył animacje w Windowsie, dostaje spokojne okno.</summary>
        public static readonly bool On = SystemParameters.ClientAreaAnimation;

        public static void To(IAnimatable what, DependencyProperty property, double? from, double to, double seconds, double wait = 0, IEasingFunction ease = null)
        {
            what.BeginAnimation(property, Make(from, to, seconds, wait, ease));
        }

        /// <summary>Z klatką na samym początku, żeby przed opóźnionym startem nie mignął stan końcowy.</summary>
        static AnimationTimeline Make(double? from, double to, double seconds, double wait, IEasingFunction ease)
        {
            if (from == null || wait <= 0) return new DoubleAnimation { From = from, To = to, Duration = TimeSpan.FromSeconds(seconds), EasingFunction = ease };
            var a = new DoubleAnimationUsingKeyFrames();
            a.KeyFrames.Add(new DiscreteDoubleKeyFrame(from.Value, TimeSpan.Zero));
            a.KeyFrames.Add(new DiscreteDoubleKeyFrame(from.Value, TimeSpan.FromSeconds(wait)));
            a.KeyFrames.Add(new EasingDoubleKeyFrame(to, TimeSpan.FromSeconds(wait + seconds), ease));
            return a;
        }

        public static void Fade(UIElement what, double from, double to, double seconds, double wait = 0)
        {
            if (On) To(what, UIElement.OpacityProperty, from, to, seconds, wait);
            else what.Opacity = to;
        }

        public static void Scale(Transform what, double from, double to, double seconds, IEasingFunction ease = null)
        {
            if (!On) return;
            To(what, ScaleTransform.ScaleXProperty, from, to, seconds, 0, ease);
            To(what, ScaleTransform.ScaleYProperty, from, to, seconds, 0, ease);
        }

        /// <summary>Kreska rysuje się od początku do końca; length to jej długość liczona grubością.</summary>
        public static void Draw(Shape line, double length, double seconds, double wait)
        {
            if (!On) { line.Opacity = 1; return; }
            line.StrokeDashArray = new DoubleCollection { length, length * 2 };
            To(line, Shape.StrokeDashOffsetProperty, length, 0, seconds, wait, new CubicEase());
            Fade(line, 0, 1, 0.05, wait);
        }
    }

    /// <summary>Wiersz listy kroków: czeka (0), trwa (1), gotowe (2).</summary>
    class Krok
    {
        static readonly Color[] Ink = { Color.FromRgb(0x7F, 0x79, 0x98), Color.FromRgb(0xF4, 0xF2, 0xFB), Color.FromRgb(0xB9, 0xB4, 0xCE) };
        public readonly string Name;
        public readonly FrameworkElement View;
        readonly Ellipse disc;
        readonly Path arc, tick;
        readonly RotateTransform turn = new RotateTransform(0, 10, 10);
        readonly SolidColorBrush ink = new SolidColorBrush(Ink[0]);
        int state;

        public Krok(string name)
        {
            Name = name;
            var ring = new Ellipse { Stroke = new SolidColorBrush(Color.FromRgb(0x3A, 0x35, 0x50)), StrokeThickness = 2 };
            disc = new Ellipse { Fill = new SolidColorBrush(Color.FromRgb(0x7C, 0x4D, 0xEB)), Opacity = 0, RenderTransformOrigin = new Point(0.5, 0.5), RenderTransform = new ScaleTransform() };
            arc = Line("M10,1 A9,9 0 0 1 19,10", new SolidColorBrush(Color.FromRgb(0xA9, 0x85, 0xFF)));
            arc.RenderTransform = turn;
            tick = Line("M5.8,10.4 L8.8,13.4 L14.4,7.4", Brushes.White);
            var mark = new Grid { Width = 20, Height = 20, Margin = new Thickness(0, 0, 12, 0) };
            foreach (UIElement e in new UIElement[] { ring, disc, arc, tick }) mark.Children.Add(e);
            var row = new StackPanel { Orientation = Orientation.Horizontal, Height = 34 };
            row.Children.Add(mark);
            row.Children.Add(new TextBlock { Text = name, Foreground = ink, VerticalAlignment = VerticalAlignment.Center });
            View = row;
        }

        static Path Line(string shape, Brush color)
        {
            return new Path
            {
                Data = Geometry.Parse(shape), Stroke = color, StrokeThickness = 2, Opacity = 0,
                StrokeStartLineCap = PenLineCap.Round, StrokeEndLineCap = PenLineCap.Round, StrokeLineJoin = PenLineJoin.Round
            };
        }

        public void Set(int to)
        {
            if (to == state) return;
            state = to;
            if (Ruch.On) ink.BeginAnimation(SolidColorBrush.ColorProperty, new ColorAnimation(Ink[to], TimeSpan.FromSeconds(0.2)));
            else ink.Color = Ink[to];
            if (to == 1)
            {
                Ruch.Fade(arc, 0, 1, 0.15);
                if (Ruch.On) turn.BeginAnimation(RotateTransform.AngleProperty, new DoubleAnimation(0, 360, TimeSpan.FromSeconds(0.8)) { RepeatBehavior = RepeatBehavior.Forever });
            }
            if (to == 2)
            {
                turn.BeginAnimation(RotateTransform.AngleProperty, null);
                Ruch.Fade(arc, arc.Opacity, 0, 0.1);
                Ruch.Fade(disc, 0, 1, 0.12);
                Ruch.Scale(disc.RenderTransform, 0.3, 1, 0.35, new BackEase { Amplitude = 0.7 });
                Ruch.Draw(tick, 7, 0.22, 0.08);
            }
        }
    }

    /// <summary>Film z najciekawszymi efektami i podpis tego, co właśnie widać. Bez filmu (np. Windows N) zostaje obraz pod spodem.</summary>
    class Pokaz
    {
        const double Shot = 3.8, Fade = 0.6; // jak w film.py
        // nazwa i opis po polsku, potem po angielsku
        static readonly string[,] Scenes =
        {
            { "Skrzydła", "Ze światła albo z bloków", "Wings", "Made of light or of blocks" },
            { "Żywe niebo", "Czarna dziura, zorza i galaktyki nad Twoim światem", "Living sky", "A black hole, auroras and galaxies above your world" },
            { "Pojazdy", "Wyjeżdżają z garażu, driftują i robią triki", "Vehicles", "They leave a garage, drift and do tricks" },
            { "Fatality", "Filmowy koniec wygranej walki", "Fatality", "A movie ending to a fight you won" },
            { "Edit na żywo", "Postać tańczy w rytm Twojej muzyki", "Live edit", "Your character dances to your music" },
            { "Deszcz i kałuże", "Krople, odbicia i mokra ziemia", "Rain and puddles", "Drops, reflections and wet ground" },
        };
        readonly MediaElement film;
        readonly TextBlock name, text;
        readonly ScaleTransform[] fills = new ScaleTransform[Scenes.GetLength(0)];
        int now = -1;

        public Pokaz(Window window, string file)
        {
            film = (MediaElement)window.FindName("Film");
            name = (TextBlock)window.FindName("CaptionName");
            text = (TextBlock)window.FindName("CaptionText");
            name.FontWeight = FontWeights.SemiBold;
            if (file == null || !Ruch.On) return;
            var marks = (StackPanel)window.FindName("Marks");
            for (int i = 0; i < fills.Length; i++)
            {
                fills[i] = new ScaleTransform(0, 1);
                marks.Children.Add(new Border
                {
                    Width = 30, Height = 3, CornerRadius = new CornerRadius(1.5), Margin = new Thickness(5, 0, 0, 0), Background = new SolidColorBrush(Color.FromArgb(0x50, 0xFF, 0xFF, 0xFF)),
                    Child = new Border { CornerRadius = new CornerRadius(1.5), Background = Brushes.White, RenderTransform = fills[i] }
                });
            }
            film.MediaOpened += (s, e) =>
            {
                Ruch.Fade(film, 0, 1, 0.8);
                Ruch.Fade((UIElement)window.FindName("Shade"), 0, 1, 0.8);
                Ruch.Fade((UIElement)window.FindName("Caption"), 0, 1, 0.5, 0.4);
                CompositionTarget.Rendering += Tick;
            };
            film.MediaEnded += (s, e) =>
            {
                film.Position = TimeSpan.Zero;
                film.Play();
            };
            film.MediaFailed += (s, e) => film.Visibility = Visibility.Collapsed;
            window.StateChanged += (s, e) =>
            {
                if (window.WindowState == WindowState.Minimized) film.Pause();
                else film.Play();
            };
            window.Closed += (s, e) =>
            {
                CompositionTarget.Rendering -= Tick;
                film.Close();
            };
            film.Source = new Uri(file);
            film.Play();
        }

        /// <summary>Podpis bieżącego ujęcia w wybranym języku.</summary>
        public void Words()
        {
            if (now < 0) return;
            name.Text = Jezyk.T(Scenes[now, 0], Scenes[now, 2]);
            text.Text = Jezyk.T(Scenes[now, 1], Scenes[now, 3]);
        }

        void Tick(object sender, EventArgs e)
        {
            // podpis zmienia się w połowie przenikania obrazów
            double at = (film.Position.TotalSeconds + Fade / 2) / Shot % fills.Length;
            int scene = (int)at;
            for (int i = 0; i < fills.Length; i++) fills[i].ScaleX = i < scene ? 1 : i == scene ? Math.Min(1, at - scene) : 0;
            if (scene == now) return;
            now = scene;
            Words();
            double wait = 0.02;
            foreach (var line in new[] { name, text })
            {
                line.RenderTransform = new TranslateTransform();
                Ruch.Fade(line, 0, 1, 0.35, wait);
                Ruch.To(line.RenderTransform, TranslateTransform.XProperty, 26, 0, 0.5, wait, new CubicEase());
                wait += 0.07;
            }
        }
    }
}
