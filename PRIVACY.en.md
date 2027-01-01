# KRS Visuals privacy policy

[Polski](PRIVACY.md) · [Player guide](docs/guide.md) · [Network connections](SECURITY.md)

Working draft dated 1 January 2027 for the local Minecraft Java 1.21.11 build. **FPS statistics are off by default. This build cannot submit statistics to a KRS service.** You can run a check on your own computer. Declining has no effect on play.

## Your choices

1. Open **Right Shift → Settings → FPS statistics**. In the other layouts, use **Screen → Theme → FPS statistics**. Opening the page only displays information. **Privacy policy** displays this document from the mod file without connecting to the network.
2. **Measure locally** starts one check to assess performance. Return to play. After a five-second warm-up, the client measures 60 seconds of active play and at least 100 frames. Menus, pauses, loading screens and lost focus suspend measurement. The next five seconds are skipped when you return. A change of world, selected range or limit status restarts the sample.
3. Return to that page to see the result. **Copy sample** places just the fields below on your system clipboard. Other software, clipboard history or clipboard sync may have access. You choose where to paste it. Leave out logs, desktop screenshots and account details.
4. **Stop and clear** stops the counter immediately and clears its result from the module. Quitting the game also ends the check. Neither the result nor consent goes into settings, shortcuts, presets or an upload queue. This does not erase the clipboard or recall information you have already shared.

Automatic effects quality uses its own short, local frame timing to adjust graphics. It works independently and passes no history or hardware settings to the statistics service.

## Contents of one sample

The counter accumulates time between world frames in a running sum and a small set of ranges. It keeps no timeline. P99 describes the time within which 99% of frames completed. Times include waits for a frame cap or vertical sync.

| Field | Value |
| --- | --- |
| Version | Protocol number and KRS release number, including the Classic suffix if applicable |
| Average FPS | A range starting at 0, 30, 45, 60, 90, 120 or 180 |
| P99 in milliseconds | A range starting at 0, 8, 12, 17, 25, 34 or 50 |
| Limit | A frame cap or VSync enabled in game settings, or both off |
| One random group | Logical processors visible to Java (1–4, 5–8, 9+), image area (up to 1 MP, up to 2.1 MP, above), configured view distance (up to 8, 9–16, 17+ chunks) or Living water active (yes or no) |

The panel shows ranges for whole numbers rounded down. Each FPS and p99 range ends just before the next value. The last range has no upper bound. Only **one** group is selected and checked during the requested measurement to avoid building a hardware profile. Samples contain no IP, UUID, nickname, installation ID, game server address, location, world, chat, file names, mod list, music, precise date or computer model.

## Conditions for a future sharing service

The controller and public contact for a statistics service have yet to be provided. Both this client and the default API settings block uploads. Please keep results out of public issues. The following describes the prepared mechanism and the conditions for enabling it.

- **Purpose and choice.** In a configured release, an adult player can review a sample and recipient details, then separately consent to sending this one sample to `api.krusejd.pl`. The purpose is to compare performance across computers and adjust the cost of effects. Sharing is optional, with no contractual requirement or effect on play. It is not used for ads, profiling or decisions about players. The 18+ restriction is a design choice for this feature. We do not collect age or date of birth.
- **Basis.** An affirmative choice in settings precedes the optional device check. Consent under GDPR Article 6(1)(a) is the intended basis for any personal data processed during a submission. You may withdraw at any time using **Stop and clear**. We attempt to cancel a pending transfer. An already received request cannot be recalled. There is no automatic retry. Withdrawal does not affect the lawfulness of processing before withdrawal.
- **Connection.** HTTPS encrypts the contents. The destination and infrastructure providers can see the connection IP address. The statistics application stores neither that address nor a hash of it. Before activation, the controller, contact, any data protection officer, recipients, locations, transfers, safeguards, legal bases and infrastructure retention must be identified. Request and IP logging must be disabled for the service, including on proxies. Backups must be checked. These details must be available before consent.
- **Database.** The API increments separate monthly counters for FPS and p99 ranges. It stores no submission rows and does not link results to accounts or player effects. A single shared traffic counter holds one minute number and a request count. It is replaced in the next active minute and cleared by maintenance when stale. Statistics cover the current and two preceding UTC calendar months. Purging runs on writes and exports and must also run regularly during inactivity. Private exports show only cells of at least 20 samples. Sample counts do not measure unique players. This threshold alone does not establish anonymity.
- **Rights.** Where personal data is processed, you can contact the controller to request access, correction, erasure, restriction and, where applicable, portability or objection. You may complain to a supervisory authority, including [UODO in Poland](https://uodo.gov.pl/). No additional identifiers are collected to trace a person's contribution to an aggregate counter. An individual contribution cannot be isolated after aggregation.

## Other client features

Statistics choices are independent of other connections. Visual preferences, language and presets are local. At your request, the installer may copy settings and your server list into the KRS profile. The mod does not retrieve launcher account files or tokens.

- **Player effects** are on by default on servers. They exchange cosmetic settings, signatures and hashes derived from identifiers and the server address. These are pseudonymous. An appearance expires one minute after the last confirmation. Switching off ends synchronization and requests removal of the entry.
- **Updates** in the full edition may check the release number and obtain signed files. Choose **Theme → Updates → Off** to opt out.
- **Skins and lyrics** may send a player name or track information to their respective services. Music functions can read current system media information. This information is outside FPS statistics. Minecraft, the launcher and third-party mods including Simple Voice Chat have their own connections and policies.

[Network hosts and controls](SECURITY.md) · [API guide](api/README.md)

References include [GDPR recitals 26 and 30 and Articles 5–8, 11 and 13](https://eur-lex.europa.eu/eli/reg/2016/679/oj?locale=EN), [Polish Electronic Communications Law, Article 399](https://api.sejm.gov.pl/eli/acts/DU/2024/1221/text.html) and [EDPB Guidelines 2/2023](https://www.edpb.europa.eu/documents/guideline/guidelines-22023-on-technical-scope-of-art-53-of-eprivacy-directive_en).
