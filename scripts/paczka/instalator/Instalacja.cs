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

        public static string Id
        {
            get
            {
                string name = Meta("wersja");
                if (!System.Text.RegularExpressions.Regex.IsMatch(name, @"\AKRS Visuals [0-9]{1,4}([.][0-9]{1,4}){1,3}\z"))
                    throw new InvalidDataException("wersja");
                return name;
            }
        }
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
            if (Environment.OSVersion.Platform != PlatformID.Win32NT) return 0;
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
                    var p = Child(Child(Parse(Read(f)), "profiles"), Entry);
                    if (p == null || !HasArgs(p)) return true;
                }
                catch (Problem) { } // o uszkodzonej liście powie zapis
                catch (IOException) { }
                catch (ArgumentException) { }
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
            // Przed zmianą katalogu sprawdzamy obie listy launchera i przygotowujemy nowe wpisy.
            var plans = Profiles().Select(f => Prepare(f, AddEntry)).ToList();
            string old = Recover(), fresh = Folder + ".nowy-" + Guid.NewGuid().ToString("N");
            Tell(Check, Jezyk.T("Launcher znaleziony", "Launcher found"), 0.6);
            bool moved = false, placed = false, first = !Directory.Exists(game);
            string target = first ? game + ".nowa-" + Guid.NewGuid().ToString("N") : game;
            Guard(fresh);
            Guard(target);
            if (Directory.Exists(fresh) || File.Exists(fresh) || first && (Directory.Exists(target) || File.Exists(target))) throw new Problem(InUse);
            try
            {
                Unpack(fresh);
                if (Directory.Exists(Folder))
                {
                    KeepOwn(Path.Combine(fresh, "mods"), fresh);
                    Move(Folder, old);
                    moved = true;
                }
                Move(fresh, Folder);
                placed = true;
                bool copy = CopySettings && CanCopy;
                if (first) Directory.CreateDirectory(target);
                if (copy) CopyFromGame(target);
                if (GivesMemory())
                    Tell(Ram, string.Format(Jezyk.T("{0} GB z {1} GB, zmienisz to w launcherze", "{0} GB of {1} GB, you can change it in the launcher"), Memory, Math.Round(Computer)), 0.5);
                Tell(List, Jezyk.T("Pozycja „KRS Visuals” obok przycisku Graj", "It will be next to the Play button"), 0.3);
                Commit(plans, delegate {
                    if (SetLanguage) SaveLanguage(target);
                    if (first) Move(target, game);
                });
            }
            catch
            {
                if (placed) Move(Folder, fresh);
                if (moved) Move(old, Folder);
                throw;
            }
            finally { Clear(fresh); if (first) Clear(target); }
            if (moved) Clear(old);
        }

        static bool Document(string name)
        {
            return name == Id + ".json" || name == "CZYTAJ.txt" || name == "README.txt" || name == "LICENSE.txt" || name == "LICENSES-MODS.txt";
        }

        void Unpack(string to)
        {
            // Detect a damaged payload before touching the installed version.
            using (var input = Resource("wersja.zip"))
            using (var sha = System.Security.Cryptography.SHA256.Create())
            {
                if (Convert.ToBase64String(sha.ComputeHash(input)) != Meta("sha256"))
                    throw new Problem(Jezyk.T("Pliki instalatora są uszkodzone. Pobierz go ponownie.", "Damaged installer files. Download the installer again."));
            }
            using (var zip = new ZipArchive(Resource("wersja.zip"), ZipArchiveMode.Read))
            {
                int done = 0;
                string top = Id + "/";
                var seen = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
                foreach (var e in zip.Entries)
                {
                    if (!e.FullName.StartsWith(top, StringComparison.Ordinal)) throw new InvalidDataException("wersja.zip");
                    string name = e.FullName.Substring(top.Length);
                    // Akceptujemy wyłącznie pliki budowane przez paczka.py. Katalog docelowy jest nowy.
                    if ((!Document(name) && !Ours.Any(m => name == "mods/" + m)) || !seen.Add(name) || e.Length < 1 || e.Length > 64L << 20)
                        throw new InvalidDataException("wersja.zip");
                    done++;
                    if (!AddSpeed && Speed.Any(m => name == "mods/" + m) || name == "mods/" + Voice && !AddVoice) continue;
                    Tell(Files, Friendly(name) + (e.Length > 100000 ? "  ·  " + Size(e.Length) : ""), (double)done / zip.Entries.Count);
                    string f = Path.Combine(to, name.Replace('/', Path.DirectorySeparatorChar));
                    Directory.CreateDirectory(Path.GetDirectoryName(f));
                    using (var input = e.Open())
                    using (var output = new FileStream(f, FileMode.CreateNew, FileAccess.Write))
                    {
                        byte[] bytes = new byte[65536];
                        long left = e.Length;
                        int n;
                        while ((n = input.Read(bytes, 0, bytes.Length)) > 0)
                        {
                            if ((left -= n) < 0) throw new InvalidDataException("wersja.zip");
                            output.Write(bytes, 0, n);
                        }
                        if (left != 0) throw new InvalidDataException("wersja.zip");
                    }
                }
                if (!seen.Contains(Id + ".json") || !Ours.All(m => seen.Contains("mods/" + m))) throw new InvalidDataException("wersja.zip");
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

        // Każda kopia gracza zachowuje własną nazwę także po kolejnej deinstalacji.
        static void Keep(string from, string folder)
        {
            Guard(from);
            Guard(folder);
            Directory.CreateDirectory(folder);
            string name = Path.GetFileName(from), to = Path.Combine(folder, name);
            for (int i = 2; File.Exists(to) || Directory.Exists(to); i++)
                to = Path.Combine(folder, Path.GetFileNameWithoutExtension(name) + " (" + i + ")" + Path.GetExtension(name));
            if (Directory.Exists(from))
            {
                Directory.CreateDirectory(to);
                foreach (string child in Directory.GetFileSystemEntries(from)) Keep(child, to);
            }
            else File.Copy(from, to);
        }

        void KeepOwn(string to, string extra)
        {
            if (!Directory.Exists(Folder)) return;
            var own = OwnMods();
            for (int i = 0; i < own.Count; i++)
            {
                Tell(Own, Path.GetFileName(own[i]), (i + 1.0) / own.Count);
                Keep(own[i], to);
            }
            foreach (string f in Directory.GetFileSystemEntries(Folder))
                if (!Path.GetFileName(f).Equals("mods", StringComparison.OrdinalIgnoreCase) && !Document(Path.GetFileName(f))) Keep(f, extra);
        }

        List<string> OwnMods()
        {
            string mods = Path.Combine(Folder, "mods");
            Guard(mods);
            if (!Directory.Exists(mods)) return new List<string>();
            return Directory.GetFileSystemEntries(mods).Where(f => !Ours.Contains(Path.GetFileName(f), StringComparer.OrdinalIgnoreCase)).ToList();
        }

        static void Guard(string file)
        {
            try
            {
                if ((File.GetAttributes(file) & FileAttributes.ReparsePoint) != 0)
                    throw new Problem(Jezyk.T("Nie można zmienić dowiązania. Sprawdź foldery gry.", "Cannot modify a link. Check the game folders."));
            }
            catch (FileNotFoundException) { }
            catch (DirectoryNotFoundException) { }
        }

        string Recover()
        {
            Guard(Path.Combine(minecraft, "versions"));
            Guard(Folder);
            Guard(game);
            string old = Folder + ".stary";
            Guard(old);
            if (Directory.Exists(old) && !Directory.Exists(Folder) && File.Exists(Path.Combine(old, Id + ".json"))) Move(old, Folder);
            if (Directory.Exists(Folder) && !Installed) throw new Problem(Jezyk.T("Folder wersji zawiera nieznane pliki. Zachowano je bez zmian.", "Unrecognized version folder. Files were left in place."));
            return Directory.Exists(old) ? old + "-" + Guid.NewGuid().ToString("N") : old;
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

        static void SaveLanguage(string target)
        {
            string dir = Path.Combine(target, "config"), file = Path.Combine(dir, "krsvisuals-jezyk.txt");
            Guard(dir);
            Guard(file);
            Directory.CreateDirectory(dir);
            string fresh = file + "." + Guid.NewGuid().ToString("N");
            try
            {
                using (var stream = new FileStream(fresh, FileMode.CreateNew, FileAccess.Write))
                using (var writer = new StreamWriter(stream, new UTF8Encoding(false))) writer.Write(Jezyk.T("pl", "en"));
                if (File.Exists(file)) File.Replace(fresh, file, null);
                else File.Move(fresh, file);
            }
            finally { if (File.Exists(fresh)) File.Delete(fresh); }
        }

        void CopyFromGame(string target)
        {
            string servers = Path.Combine(minecraft, "servers.dat"), options = Path.Combine(minecraft, "options.txt");
            Tell(Settings, Jezyk.T("Lista serwerów", "Server list"), 0.4);
            Guard(servers);
            Guard(options);
            if (File.Exists(servers)) File.Copy(servers, Path.Combine(target, "servers.dat"));
            Tell(Settings, Jezyk.T("Klawisze, głośność i czułość myszy", "Keys, volume and mouse sensitivity"), 1);
            if (File.Exists(options))
            {
                // bez numeru wersji gra uznaje plik za bardzo stary i odrzuca cały; klawisze zapisane liczbami są sprzed 1.13
                var rows = Read(options).Split(new[] { '\r', '\n' }, StringSplitOptions.RemoveEmptyEntries).Where(r => Safe.Any(prefix => r.StartsWith(prefix, StringComparison.Ordinal)) && (!r.StartsWith("key_") || r.Contains(":key.")));
                File.WriteAllLines(Path.Combine(target, "options.txt"), new[] { "version:" + Meta("dane") }.Concat(rows), new UTF8Encoding(false));
            }
        }

        public void Uninstall()
        {
            Tell(OffList, Jezyk.T("Twoje inne wersje zostają", "Your other versions stay"), 0.5);
            var plans = Profiles().Select(f => Prepare(f, p => p.Remove(Entry))).ToList();
            string old = Recover();
            KeepOwn(Path.Combine(game, "twoje-mody"), Path.Combine(game, "twoje-pliki"));
            Tell(Erase, Jezyk.T("Światy i ustawienia zostają", "Worlds and settings stay"), 0.5);
            bool moved = Directory.Exists(Folder);
            if (moved) Move(Folder, old);
            try { Commit(plans); }
            catch { if (moved) Move(old, Folder); throw; }
            if (moved) Clear(old);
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

        const int MaxText = 16 << 20;

        static string Read(string file)
        {
            Guard(file);
            using (var f = File.OpenRead(file))
            {
                if (f.Length > MaxText) throw new Problem(Jezyk.T("Plik ustawień jest zbyt duży.", "Settings file is too large."));
                using (var input = new StreamReader(f, new UTF8Encoding(false, true))) return input.ReadToEnd();
            }
        }

        static Dictionary<string, object> Parse(string text)
        {
            var json = new JavaScriptSerializer { MaxJsonLength = MaxText, RecursionLimit = 64 };
            return json.Deserialize<Dictionary<string, object>>(text);
        }

        class Edit
        {
            public string FileName, Before, After;
        }

        static Edit Prepare(string file, Action<IDictionary<string, object>> change)
        {
            Guard(file + ".krs-kopia");
            if (Directory.Exists(file + ".krs-kopia")) throw new Problem(InUse);
            string before = Read(file);
            Dictionary<string, object> root;
            try { root = Parse(before); }
            catch (ArgumentException) { root = null; }
            catch (InvalidOperationException) { root = null; }
            object list, existing;
            if (root == null || root.TryGetValue("profiles", out list) && !(list is Dictionary<string, object>))
                throw new Problem(string.Format(Jezyk.T("Lista launchera ({0}) jest uszkodzona. Włącz launcher, zamknij go i spróbuj ponownie.",
                    "The launcher's list ({0}) is damaged. Open the launcher, close it and try again."), Path.GetFileName(file)));
            var profiles = Child(root, "profiles");
            if (profiles == null) root["profiles"] = profiles = new Dictionary<string, object>();
            if (profiles.TryGetValue(Entry, out existing) && !(existing is Dictionary<string, object>))
                throw new Problem(Jezyk.T("Pozycja KRS Visuals jest uszkodzona.", "The KRS Visuals entry is damaged."));
            change(profiles);
            var json = new JavaScriptSerializer { MaxJsonLength = MaxText, RecursionLimit = 64 };
            string after = json.Serialize(root);
            if (Encoding.UTF8.GetByteCount(after) > MaxText) throw new InvalidDataException("launcher");
            return new Edit { FileName = file, Before = before, After = after };
        }

        static void Commit(List<Edit> plans, Action finish = null)
        {
            var saved = new Stack<Edit>();
            try
            {
                foreach (var plan in plans)
                {
                    string file = plan.FileName, fresh = file + ".krs-" + Guid.NewGuid().ToString("N");
                    try
                    {
                        using (var f = new FileStream(fresh, FileMode.CreateNew, FileAccess.Write))
                        using (var w = new StreamWriter(f, new UTF8Encoding(false))) w.Write(plan.After);
                        if (Read(file) != plan.Before) throw new Problem(InUse);
                        File.Replace(fresh, file, file + ".krs-kopia");
                        saved.Push(plan);
                    }
                    finally { if (File.Exists(fresh)) File.Delete(fresh); }
                }
                if (finish != null) finish();
            }
            catch
            {
                foreach (var plan in saved)
                    if (Read(plan.FileName) == plan.After) File.Replace(plan.FileName + ".krs-kopia", plan.FileName, null);
                throw;
            }
        }
    }
}
