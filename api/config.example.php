<?php
// Skopiuj ten plik jako config.php i wpisz swoje dane. config.php nigdy nie trafia na GitHub.
return [
    // MySQL z DirectAdmina:
    'dsn' => 'mysql:host=localhost;dbname=NAZWA_BAZY;charset=utf8mb4',
    'user' => 'UZYTKOWNIK_BAZY',
    'password' => 'HASLO_BAZY',
    // albo bez MySQL, w zamkniętym podfolderze (hosting zwykle pozwala PHP pisać tylko w folderze subdomeny):
    // 'dsn' => 'sqlite:' . __DIR__ . '/.baza/efekty.sqlite',

    // losowy sekret o długości co najmniej 32 bajtów do liczenia zapytań bez zapisywania adresów IP
    'secret' => 'WPISZ_LOSOWY_TEKST',
    // co ile sekund mod ma pytać; większa liczba odciąża hosting
    'every' => 10,

    // The local CLI needs only the list of approved public builds. Keep network collection closed.
    // Review PRIVACY.md, operators, logs and retention before enabling both switches.
    'performance' => [
        'enabled' => false,
        'logs_reviewed' => false,
        'releases' => [], // e.g. ['1.0.5', '1.0.5-classic'] for local testing
    ],
];
