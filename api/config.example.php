<?php
// Skopiuj ten plik jako config.php i wpisz swoje dane. config.php nigdy nie trafia na GitHub.
return [
    // MySQL z DirectAdmina:
    'dsn' => 'mysql:host=localhost;dbname=NAZWA_BAZY;charset=utf8mb4',
    'user' => 'UZYTKOWNIK_BAZY',
    'password' => 'HASLO_BAZY',
    // albo bez MySQL, w zamkniętym podfolderze (hosting zwykle pozwala PHP pisać tylko w folderze subdomeny):
    // 'dsn' => 'sqlite:' . __DIR__ . '/.baza/efekty.sqlite',

    // dowolny długi losowy tekst; służy do liczenia zapytań bez zapisywania adresów IP
    'secret' => 'WPISZ_LOSOWY_TEKST',
    // co ile sekund mod ma pytać; większa liczba odciąża hosting
    'every' => 10,
];
