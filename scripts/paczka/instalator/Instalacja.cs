// Praca instalatora bez okna: pliki wersji, pozycja na liście launchera, odinstalowanie.
// Nie łączy się z internetem i nie dotyka plików z kontami.
using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.IO.Compression;
using System.Linq;
using System.Reflection;
using System.Runtime.InteropServices;
using System.Text;
using System.Threading;
using System.Web.Script.Serialization;

namespace KrsVisuals
{
    /// <summary>Komunikat dla gracza, nie błąd programu.</summary>
    public class Problem : Exception
    {
        public Problem(string text) : base(text) { }
    }

    public class Instalacja
    {
        const string Entry = "krs-visuals";
        const string Sodium = "sodium.jar", Voice = "voicechat.jar";
        /// <summary>Mody, które przyspieszają grę; gracz wybiera je razem.</summary>
        static readonly string[] Speed = { Sodium, "lithium.jar", "ferritecore.jar", "immediatelyfast.jar" };
        // to samo daje launcher, tylko z większą pamięcią; argumenty profilu zastępują jego własne w całości
        const string JavaArgs = "-Xmx{0}G -XX:+UnlockExperimentalVMOptions -XX:+UseG1GC -XX:G1NewSizePercent=20 -XX:G1ReservePercent=20 -XX:MaxGCPauseMillis=50 -XX:G1HeapRegionSize=32M";
        const int Memory = 4;
        static string InUse { get { return Jezyk.T("Pliki KRS Visuals są w użyciu. Zamknij Minecrafta i spróbuj ponownie.", "KRS Visuals files are in use. Close Minecraft and try again."); } }
        // pliki, które sami wkładamy do folderu mods; inne należą do gracza
        static readonly string[] Ours = { "krs-visuals.jar", "fabric-api.jar", Sodium, "lithium.jar", "ferritecore.jar", "immediatelyfast.jar", Voice };
        static readonly string[] ProfileFiles = { "launcher_profiles.json", "launcher_profiles_microsoft_store.json" };
        // ustawienia, które znaczą to samo w każdej wersji gry
        static readonly string[] Safe = { "lang:", "fov:", "mouseSensitivity:", "guiScale:", "renderDistance:", "maxFps:", "enableVsync:", "fullscreen:", "gamma:",
            "autoJump:", "toggleCrouch:", "toggleSprint:", "invertYMouse:", "mainHand:", "narrator:", "onboardAccessibility:", "tutorialStep:", "soundCategory_", "key_key." };

        readonly string minecraft, game;
        public bool AddSpeed = true, AddVoice = true, CopySettings = true, SetLanguage;
        /// <summary>Pamięć tego komputera w GB.</summary>
        public double Computer = ComputerMemory();
        /// <summary>Co się właśnie dzieje: krok z Plan, szczegół i jaka część kroku już za nami. Woła ją wątek pracy.</summary>
        public Action<string, string, double> Tell = delegate { };

        static string Check { get { return Jezyk.T("Sprawdzam launcher", "Checking the launcher"); } }
        static string Files { get { return Jezyk.T("Rozpakowuję mody", "Unpacking the mods"); } }
        static string Own { get { return Jezyk.T("Zachowuję Twoje mody", "Keeping your own mods"); } }
        static string Settings { get { return Jezyk.T("Kopiuję serwery i ustawienia", "Copying servers and settings"); } }
        static string Ram { get { return Jezyk.T("Przydzielam pamięć grze", "Setting the game's memory"); } }
        static string List { get { return Jezyk.T("Dodaję wersję do launchera", "Adding it to the launcher"); } }
        static string OffList { get { return Jezyk.T("Usuwam z listy launchera", "Removing it from the launcher"); } }
        static string Erase { get { return Jezyk.T("Usuwam pliki", "Deleting the files"); } }

        public Instalacja(string minecraft, string game)
        {
            this.minecraft = minecraft;
            this.game = game;
        }

        public static Instalacja Default()
        {
            string roaming = Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData);
            return new Instalacja(Path.Combine(roaming, ".minecraft"), Path.Combine(roaming, "KRS Visuals"));
        }

        public static string Id { get { return Meta("wersja"); } }
        public static string ModVersion { get { return Meta("mod"); } }
        string Folder { get { return Path.Combine(minecraft, "versions", Id); } }
        public bool Installed { get { return File.Exists(Path.Combine(Folder, Id + ".json")); } }
        public bool HasSpeed { get { return File.Exists(Path.Combine(Folder, "mods", Sodium)); } }
        public bool HasVoice { get { return File.Exists(Path.Combine(Folder, "mods", Voice)); } }
        public bool HasLauncher { get { return Profiles().Any(); } }

        /// <summary>Pierwsza instalacja: jest skąd skopiować ustawienia i jeszcze ich nie mamy.</summary>
        public bool CanCopy
        {
            get { return !Directory.Exists(game) && (File.Exists(Path.Combine(minecraft, "options.txt")) || File.Exists(Path.Combine(minecraft, "servers.dat"))); }
        }

        // ---- pamięć ----

        [StructLayout(LayoutKind.Sequential)]
        class MemoryStatus
        {
            public uint Length = 64, Load;
            public ulong Total, Free, TotalPage, FreePage, TotalVirtual, FreeVirtual, Extended;
        }

        [DllImport("kernel32.dll")]
        static extern bool GlobalMemoryStatusEx([In, Out] MemoryStatus status);

        static double ComputerMemory()
        {
            var m = new MemoryStatus();
            return GlobalMemoryStatusEx(m) ? m.Total / 1073741824.0 : 0;
        }

        /// <summary>
        /// Launcher daje grze 2 GB. Komputer z co najmniej 12 GB (część bywa zajęta przez grafikę) może dać więcej, słabszy zostaje przy tym, co ma.
        /// Ustawiamy to raz: gdy w profilu są już argumenty, należą do gracza.
        /// </summary>
        bool GivesMemory()
        {
            if (Computer < 11) return false;
            foreach (string f in Profiles())
                try
                {
                    var p = Child(Child(new JavaScriptSerializer { MaxJsonLength = int.MaxValue }.Deserialize<Dictionary<string, object>>(File.ReadAllText(f, Encoding.UTF8)), "profiles"), Entry);
                    if (p == null || !HasArgs(p)) return true;
                }
                catch (ArgumentException) { } // o uszkodzonej liście powie zapis
                catch (InvalidOperationException) { }
            return false;
        }

        static Dictionary<string, object> Child(IDictionary<string, object> from, string name)
        {
            object o;
            return from != null && from.TryGetValue(name, out o) ? o as Dictionary<string, object> : null;
        }

        static bool HasArgs(IDictionary<string, object> profile)
        {
            object o;
            return profile.TryGetValue("javaArgs", out o) && !string.IsNullOrWhiteSpace(o as string);
        }

        static string Meta(string name)
        {
            using (var r = new StreamReader(Resource("wersja.txt")))
                foreach (string row in r.ReadToEnd().Split('\n'))
                    if (row.StartsWith(name + "=")) return row.Substring(name.Length + 1).Trim();
            throw new InvalidOperationException(name);
        }

        public static Stream Resource(string name)
        {
            return Assembly.GetExecutingAssembly().GetManifestResourceStream(name);
        }

        IEnumerable<string> Profiles()
        {
            return ProfileFiles.Select(f => Path.Combine(minecraft, f)).Where(File.Exists);
        }

        // ---- launcher ----

        /// <summary>Launcher zapisuje swoją listę także przy zamykaniu, więc musi być zamknięty, zanim coś do niej dopiszemy.</summary>
        public static List<Process> Launchers()
        {
            return Process.GetProcesses().Where(p => p.ProcessName == "Minecraft" || p.ProcessName == "MinecraftLauncher").ToList();
        }

        public static bool CloseLauncher()
        {
            foreach (var p in Launchers())
                try { if (p.MainWindowHandle != IntPtr.Zero) p.CloseMainWindow(); }
                catch (InvalidOperationException) { } // zdążył się zamknąć
            for (int i = 0; i < 50 && Launchers().Count > 0; i++) Thread.Sleep(200);
            return Launchers().Count == 0;
        }

        public static bool OpenLauncher()
        {
            string old = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFilesX86), "Minecraft Launcher", "MinecraftLauncher.exe");
            try
            {
                if (File.Exists(old)) Process.Start(old);
                else Process.Start("explorer.exe", @"shell:AppsFolder\Microsoft.4297127D64EC6_8wekyb3d8bbwe!Minecraft");
                return true;
            }
            catch (System.ComponentModel.Win32Exception) { return false; }
        }

        /// <summary>Kroki, które naprawdę będą potrzebne, po kolei.</summary>
        public List<string> Plan(bool remove)
        {
            bool own = OwnMods().Count > 0;
            var steps = new List<string> { remove ? OffList : Check };
            if (!remove) steps.Add(Files);
            if (own) steps.Add(Own);
            if (!remove && CopySettings && CanCopy) steps.Add(Settings);
            if (!remove && GivesMemory()) steps.Add(Ram);
            steps.Add(remove ? Erase : List);
            return steps;
        }

        // ---- instalacja ----

        public void Install()
        {
            Tell(Check, Jezyk.T("Szukam folderu gry", "Looking for the game folder"), 0);
            if (!HasLauncher)
                throw new Problem(Jezyk.T("Nie widzę launchera Minecrafta. Zainstaluj go z minecraft.net, włącz raz, zaloguj się i spróbuj ponownie.", "Minecraft Launcher not found. Install it from minecraft.net, open it once, sign in and try again."));
            string fresh = Folder + ".nowy", old = Folder + ".stary";
            Clear(fresh);
            Clear(old);
            Tell(Check, Jezyk.T("Launcher znaleziony", "Launcher found"), 0.6);
            Unpack(fresh);
            if (Directory.Exists(Folder))
            {
                KeepOwn(Path.Combine(fresh, "mods"));
                Move(Folder, old);
            }
            try { Move(fresh, Folder); }
            catch
            {
                if (Directory.Exists(old) && !Directory.Exists(Folder)) Directory.Move(old, Folder);
                throw;
            }
            Clear(old);
            bool copy = CopySettings && CanCopy;
            Directory.CreateDirectory(game);
            if (copy) CopyFromGame();
            if (SetLanguage) SaveLanguage();
            if (GivesMemory())
                Tell(Ram, string.Format(Jezyk.T("{0} GB z {1} GB, zmienisz to w launcherze", "{0} GB of {1} GB, you can change it in the launcher"), Memory, Math.Round(Computer)), 0.5);
            Tell(List, Jezyk.T("Pozycja „KRS Visuals” obok przycisku Graj", "It will be next to the Play button"), 0.3);
            foreach (string f in Profiles().ToList()) Edit(f, AddEntry);
        }

        void Unpack(string to)
        {
            using (var zip = new ZipArchive(Resource("wersja.zip"), ZipArchiveMode.Read))
            {
                int done = 0;
                string top = Id + "/";
                foreach (var e in zip.Entries)
                {
                    if (!e.FullName.StartsWith(top) || e.FullName.Contains("..")) throw new InvalidDataException(e.FullName);
                    string name = e.FullName.Substring(top.Length);
                    done++;
                    if (!AddSpeed && Speed.Any(m => name == "mods/" + m) || name == "mods/" + Voice && !AddVoice) continue;
                    Tell(Files, Friendly(name) + (e.Length > 100000 ? "  ·  " + Size(e.Length) : ""), (double)done / zip.Entries.Count);
                    string f = Path.Combine(to, name.Replace('/', '\\'));
                    Directory.CreateDirectory(Path.GetDirectoryName(f));
                    e.ExtractToFile(f, true);
                }
            }
        }

        static string Friendly(string file)
        {
            switch (Path.GetFileName(file))
            {
                case "krs-visuals.jar": return "KRS Visuals " + ModVersion;
                case "fabric-api.jar": return "Fabric API";
                case Sodium: return "Sodium";
                case "lithium.jar": return "Lithium";
                case "ferritecore.jar": return "FerriteCore";
                case "immediatelyfast.jar": return "ImmediatelyFast";
                case Voice: return "Simple Voice Chat";
                case "CZYTAJ.txt":
                case "README.txt": return Jezyk.T("Instrukcja", "Instructions");
                case "LICENSE.txt":
                case "LICENSES-MODS.txt": return Jezyk.T("Licencja", "License");
                default: return Jezyk.T("Opis wersji dla launchera", "Version file for the launcher");
            }
        }

        static string Size(long bytes)
        {
            return (bytes / 1048576.0).ToString("0.0", System.Globalization.CultureInfo.GetCultureInfo(Jezyk.T("pl-PL", "en-US"))) + " MB";
        }

        void KeepOwn(string to)
        {
            var own = OwnMods();
            for (int i = 0; i < own.Count; i++)
            {
                Tell(Own, Path.GetFileName(own[i]), (i + 1.0) / own.Count);
                Directory.CreateDirectory(to);
                File.Copy(own[i], Path.Combine(to, Path.GetFileName(own[i])), true);
            }
        }

        /// <summary>Mody dołożone przez gracza.</summary>
        List<string> OwnMods()
        {
            string mods = Path.Combine(Folder, "mods");
            if (!Directory.Exists(mods)) return new List<string>();
            return Directory.GetFiles(mods).Where(f => !Ours.Contains(Path.GetFileName(f), StringComparer.OrdinalIgnoreCase)).ToList();
        }

        string LanguageFile { get { return Path.Combine(game, "config", "krsvisuals-jezyk.txt"); } }

        /// <summary>Język wybrany wcześniej w grze albo w instalatorze; null, gdy nikt nie wybierał.</summary>
        public bool? ChosenPolish
        {
            get
            {
                try { return File.Exists(LanguageFile) ? !File.ReadAllText(LanguageFile).Trim().StartsWith("en", StringComparison.OrdinalIgnoreCase) : (bool?)null; }
                catch (IOException) { return null; }
                catch (UnauthorizedAccessException) { return null; }
            }
        }

        void SaveLanguage()
        {
            Directory.CreateDirectory(Path.GetDirectoryName(LanguageFile));
            File.WriteAllText(LanguageFile, Jezyk.T("pl", "en"));
        }

        void CopyFromGame()
        {
            string servers = Path.Combine(minecraft, "servers.dat"), options = Path.Combine(minecraft, "options.txt");
            Tell(Settings, Jezyk.T("Lista serwerów", "Server list"), 0.4);
            if (File.Exists(servers)) File.Copy(servers, Path.Combine(game, "servers.dat"));
            Tell(Settings, Jezyk.T("Klawisze, głośność i czułość myszy", "Keys, volume and mouse sensitivity"), 1);
            if (File.Exists(options))
            {
                // bez numeru wersji gra uznaje plik za bardzo stary i odrzuca cały; klawisze zapisane liczbami są sprzed 1.13
                var rows = File.ReadAllLines(options).Where(r => Safe.Any(r.StartsWith) && (!r.StartsWith("key_") || r.Contains(":key.")));
                File.WriteAllLines(Path.Combine(game, "options.txt"), new[] { "version:" + Meta("dane") }.Concat(rows), new UTF8Encoding(false));
            }
        }

        public void Uninstall()
        {
            Tell(OffList, Jezyk.T("Twoje inne wersje zostają", "Your other versions stay"), 0.5);
            foreach (string f in Profiles().ToList()) Edit(f, p => p.Remove(Entry));
            KeepOwn(Path.Combine(game, "twoje-mody"));
            Tell(Erase, Jezyk.T("Światy i ustawienia zostają", "Worlds and settings stay"), 0.5);
            Clear(Folder);
        }

        static void Move(string from, string to)
        {
            // antywirus potrafi chwilę trzymać świeże pliki
            for (int i = 0; ; i++)
            {
                try { Directory.Move(from, to); return; }
                catch (IOException) { if (i == 15) throw new Problem(InUse); }
                catch (UnauthorizedAccessException) { if (i == 15) throw new Problem(InUse); }
                Thread.Sleep(200);
            }
        }

        static void Clear(string dir)
        {
            if (!Directory.Exists(dir)) return;
            try { Directory.Delete(dir, true); }
            catch (IOException) { throw new Problem(InUse); }
            catch (UnauthorizedAccessException) { throw new Problem(InUse); }
        }

        // ---- lista launchera ----

        void AddEntry(IDictionary<string, object> profiles)
        {
            string now = DateTime.UtcNow.ToString("yyyy-MM-dd'T'HH:mm:ss.fff'Z'", System.Globalization.CultureInfo.InvariantCulture);
            object known;
            var p = profiles.TryGetValue(Entry, out known) ? known as Dictionary<string, object> : null;
            if (p == null) p = new Dictionary<string, object> { { "created", now } };
            p["name"] = "KRS Visuals";
            p["type"] = "custom";
            p["lastUsed"] = now; // launcher pokazuje ostatnio używaną
            p["lastVersionId"] = Id;
            p["gameDir"] = game;
            if (Computer >= 11 && !HasArgs(p)) p["javaArgs"] = string.Format(JavaArgs, Memory);
            using (var m = new MemoryStream())
            {
                using (var s = Resource("ikona.png")) s.CopyTo(m);
                p["icon"] = "data:image/png;base64," + Convert.ToBase64String(m.ToArray());
            }
            profiles[Entry] = p;
        }

        static void Edit(string file, Action<IDictionary<string, object>> change)
        {
            var json = new JavaScriptSerializer { MaxJsonLength = int.MaxValue };
            Dictionary<string, object> root;
            try { root = json.Deserialize<Dictionary<string, object>>(File.ReadAllText(file, Encoding.UTF8)); }
            catch (ArgumentException) { root = null; }
            catch (InvalidOperationException) { root = null; }
            if (root == null) throw new Problem(string.Format(Jezyk.T("Lista launchera ({0}) jest uszkodzona. Włącz launcher, zamknij go i spróbuj ponownie.",
                "The launcher's list ({0}) is damaged. Open the launcher, close it and try again."), Path.GetFileName(file)));
            object list;
            var profiles = root.TryGetValue("profiles", out list) ? list as Dictionary<string, object> : null;
            if (profiles == null) root["profiles"] = profiles = new Dictionary<string, object>();
            change(profiles);
            // najpierw obok, potem podmiana z kopią poprzedniej: przerwany zapis niczego nie psuje
            string fresh = file + ".krs-nowy";
            File.WriteAllText(fresh, json.Serialize(root), new UTF8Encoding(false));
            File.Replace(fresh, file, file + ".krs-kopia");
        }
    }
}
