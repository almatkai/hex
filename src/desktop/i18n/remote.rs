//! Remote dictation interface strings, beside [`super::TRANSLATIONS`] and
//! the French, Portuguese, Russian, Hungarian, Turkish, Italian, and
//! Dutch tables. Not yet
//! reviewed by native speakers.

/// Columns: Polish, Chinese (Simplified), Japanese, German, Spanish, Ukrainian.
#[rustfmt::skip]
pub(super) const TRANSLATIONS: &[(&str, [&str; 6])] = &[
    ("Confirm remove", ["Potwierdź usunięcie", "确认移除", "削除を確認", "Entfernen bestätigen", "Confirmar eliminación", "Підтвердити видалення"]),
    ("Remove…", ["Usuń…", "移除…", "削除…", "Entfernen…", "Eliminar…", "Видалити…"]),
    ("Remote dictation", ["Zdalne dyktowanie", "远程听写", "リモート音声入力", "Ferndiktat", "Dictado remoto", "Віддалене диктування"]),
    ("Dictate from a paired phone over Tailscale", ["Dyktuj ze sparowanego telefonu przez Tailscale", "通过 Tailscale 从已配对的手机听写", "ペアリングしたスマートフォンからTailscale経由で音声入力", "Mit einem gekoppelten Telefon über Tailscale diktieren", "Dicta desde un teléfono vinculado mediante Tailscale", "Диктуйте зі сполученого телефона через Tailscale"]),
    ("Paired devices", ["Sparowane urządzenia", "已配对的设备", "ペアリング済みデバイス", "Gekoppelte Geräte", "Dispositivos vinculados", "Сполучені пристрої"]),
    ("Pair device", ["Sparuj urządzenie", "配对设备", "デバイスをペアリング", "Gerät koppeln", "Vincular dispositivo", "Сполучити пристрій"]),
    ("Process transcripts from the phone", ["Przetwarzaj transkrypcje z telefonu", "处理手机发来的转录", "スマートフォンの文字起こしを処理", "Transkripte vom Telefon verarbeiten", "Procesar transcripciones del teléfono", "Обробляти транскрипції з телефона"]),
    ("If the phone cannot connect, allow this port only on the Tailscale interface in Windows Firewall.", ["Jeśli telefon nie może się połączyć, zezwól na ten port tylko w interfejsie Tailscale w Zaporze Windows.", "如果手机无法连接，请在 Windows 防火墙中仅为 Tailscale 接口允许此端口。", "スマートフォンが接続できない場合は、WindowsファイアウォールでTailscaleインターフェースのこのポートのみを許可してください。", "Wenn das Telefon keine Verbindung herstellen kann, diesen Port in der Windows-Firewall nur für die Tailscale-Schnittstelle freigeben.", "Si el teléfono no se conecta, permite este puerto solo en la interfaz Tailscale del Firewall de Windows.", "Якщо телефон не підключається, дозвольте цей порт лише для інтерфейсу Tailscale у брандмауері Windows."]),
    ("Pairing code expires in five minutes", ["Kod parowania wygasa za pięć minut", "配对码将在五分钟后过期", "ペアリングコードは5分で期限切れになります", "Kopplungscode läuft in fünf Minuten ab", "El código de vinculación caduca en cinco minutos", "Код сполучення дійсний п’ять хвилин"]),
    ("Pairing payload", ["Dane parowania", "配对数据", "ペアリングデータ", "Kopplungsdaten", "Datos de vinculación", "Дані сполучення"]),
    ("Pairing QR code", ["Kod QR parowania", "配对二维码", "ペアリングQRコード", "QR-Code zur Kopplung", "Código QR de vinculación", "QR-код сполучення"]),
    ("No Tailscale address", ["Brak adresu Tailscale", "没有 Tailscale 地址", "Tailscaleアドレスがありません", "Keine Tailscale-Adresse", "Sin dirección Tailscale", "Немає адреси Tailscale"]),
    ("Remote listener unavailable", ["Zdalny odbiornik niedostępny", "远程监听不可用", "リモートリスナーを利用できません", "Remote-Listener nicht verfügbar", "Receptor remoto no disponible", "Віддалений слухач недоступний"]),
    ("Remote device store unavailable", ["Magazyn urządzeń niedostępny", "远程设备存储不可用", "リモートデバイスストアを利用できません", "Gerätespeicher nicht verfügbar", "Almacén de dispositivos no disponible", "Сховище пристроїв недоступне"]),
    ("Could not bind the Tailscale address and port", ["Nie można otworzyć adresu i portu Tailscale", "无法绑定 Tailscale 地址和端口", "Tailscaleのアドレスとポートを使用できません", "Tailscale-Adresse und Port konnten nicht gebunden werden", "No se pudo abrir la dirección y el puerto Tailscale", "Не вдалося відкрити адресу й порт Tailscale"]),
];

#[rustfmt::skip]
pub(super) const FRENCH: &[(&str, &str)] = &[
    ("Confirm remove", "Confirmer le retrait"),
    ("Remove…", "Retirer…"),
    ("Remote dictation", "Dictée à distance"),
    ("Dictate from a paired phone over Tailscale", "Dictez depuis un téléphone associé via Tailscale"),
    ("Paired devices", "Appareils associés"),
    ("Pair device", "Associer un appareil"),
    ("Process transcripts from the phone", "Traiter les transcriptions du téléphone"),
    ("If the phone cannot connect, allow this port only on the Tailscale interface in Windows Firewall.", "Si le téléphone ne se connecte pas, autorisez ce port uniquement sur l’interface Tailscale dans le pare-feu Windows."),
    ("Pairing code expires in five minutes", "Le code d’association expire dans cinq minutes"),
    ("Pairing payload", "Données d’association"),
    ("Pairing QR code", "Code QR d’association"),
    ("No Tailscale address", "Aucune adresse Tailscale"),
    ("Remote listener unavailable", "Écoute à distance indisponible"),
    ("Remote device store unavailable", "Stockage des appareils indisponible"),
    ("Could not bind the Tailscale address and port", "Impossible d’ouvrir l’adresse et le port Tailscale"),
];

#[rustfmt::skip]
pub(super) const PORTUGUESE: &[(&str, &str)] = &[
    ("Confirm remove", "Confirmar remoção"),
    ("Remove…", "Remover…"),
    ("Remote dictation", "Ditado remoto"),
    ("Dictate from a paired phone over Tailscale", "Dite de um telefone pareado pelo Tailscale"),
    ("Paired devices", "Dispositivos pareados"),
    ("Pair device", "Parear dispositivo"),
    ("Process transcripts from the phone", "Processar transcrições do telefone"),
    ("If the phone cannot connect, allow this port only on the Tailscale interface in Windows Firewall.", "Se o telefone não conectar, permita esta porta apenas na interface Tailscale no Firewall do Windows."),
    ("Pairing code expires in five minutes", "O código de pareamento expira em cinco minutos"),
    ("Pairing payload", "Dados de pareamento"),
    ("Pairing QR code", "Código QR de pareamento"),
    ("No Tailscale address", "Sem endereço Tailscale"),
    ("Remote listener unavailable", "Receptor remoto indisponível"),
    ("Remote device store unavailable", "Armazenamento de dispositivos indisponível"),
    ("Could not bind the Tailscale address and port", "Não foi possível abrir o endereço e a porta Tailscale"),
];

#[rustfmt::skip]
pub(super) const RUSSIAN: &[(&str, &str)] = &[
    ("Confirm remove", "Подтвердить удаление"),
    ("Remove…", "Удалить…"),
    ("Remote dictation", "Удалённая диктовка"),
    ("Dictate from a paired phone over Tailscale", "Диктуйте с сопряжённого телефона через Tailscale"),
    ("Paired devices", "Сопряжённые устройства"),
    ("Pair device", "Подключить устройство"),
    ("Process transcripts from the phone", "Обрабатывать расшифровки с телефона"),
    ("If the phone cannot connect, allow this port only on the Tailscale interface in Windows Firewall.", "Если телефон не подключается, разрешите этот порт только для интерфейса Tailscale в брандмауэре Windows."),
    ("Pairing code expires in five minutes", "Код сопряжения действует пять минут"),
    ("Pairing payload", "Данные сопряжения"),
    ("Pairing QR code", "QR-код сопряжения"),
    ("No Tailscale address", "Нет адреса Tailscale"),
    ("Remote listener unavailable", "Удалённый приёмник недоступен"),
    ("Remote device store unavailable", "Хранилище устройств недоступно"),
    ("Could not bind the Tailscale address and port", "Не удалось открыть адрес и порт Tailscale"),
];

#[rustfmt::skip]
pub(super) const HUNGARIAN: &[(&str, &str)] = &[
    ("Confirm remove", "Eltávolítás megerősítése"),
    ("Remove…", "Eltávolítás…"),
    ("Remote dictation", "Távoli diktálás"),
    ("Dictate from a paired phone over Tailscale", "Diktáljon párosított telefonról a Tailscale-en keresztül"),
    ("Paired devices", "Párosított eszközök"),
    ("Pair device", "Eszköz párosítása"),
    ("Process transcripts from the phone", "A telefonról érkező átiratok feldolgozása"),
    ("If the phone cannot connect, allow this port only on the Tailscale interface in Windows Firewall.", "Ha a telefon nem tud csatlakozni, a Windows tűzfalban csak a Tailscale-csatolón engedélyezze ezt a portot."),
    ("Pairing code expires in five minutes", "A párosítókód öt perc múlva lejár"),
    ("Pairing payload", "Párosítási adatok"),
    ("Pairing QR code", "Párosítási QR-kód"),
    ("No Tailscale address", "Nincs Tailscale-cím"),
    ("Remote listener unavailable", "A távoli figyelő nem érhető el"),
    ("Remote device store unavailable", "A távoli eszközök tárolója nem érhető el"),
    ("Could not bind the Tailscale address and port", "Nem sikerült lefoglalni a Tailscale-címet és -portot"),
];

#[rustfmt::skip]
pub(super) const TURKISH: &[(&str, &str)] = &[
    ("Confirm remove", "Kaldırmayı onayla"),
    ("Remove…", "Kaldır…"),
    ("Remote dictation", "Uzaktan dikte"),
    ("Dictate from a paired phone over Tailscale", "Eşlenmiş bir telefondan Tailscale üzerinden dikte edin"),
    ("Paired devices", "Eşlenmiş cihazlar"),
    ("Pair device", "Cihaz eşle"),
    ("Process transcripts from the phone", "Telefondan gelen transkriptleri işle"),
    ("If the phone cannot connect, allow this port only on the Tailscale interface in Windows Firewall.", "Telefon bağlanamazsa Windows Güvenlik Duvarı'nda bu bağlantı noktasına yalnızca Tailscale arabiriminde izin verin."),
    ("Pairing code expires in five minutes", "Eşleme kodunun süresi beş dakika içinde dolar"),
    ("Pairing payload", "Eşleme verileri"),
    ("Pairing QR code", "Eşleme QR kodu"),
    ("No Tailscale address", "Tailscale adresi yok"),
    ("Remote listener unavailable", "Uzak dinleyici kullanılamıyor"),
    ("Remote device store unavailable", "Uzak cihaz deposu kullanılamıyor"),
    ("Could not bind the Tailscale address and port", "Tailscale adresi ve bağlantı noktası bağlanamadı"),
];

#[rustfmt::skip]
pub(super) const ITALIAN: &[(&str, &str)] = &[
    ("Confirm remove", "Conferma rimozione"),
    ("Remove…", "Rimuovi…"),
    ("Remote dictation", "Dettatura remota"),
    ("Dictate from a paired phone over Tailscale", "Detta da un telefono abbinato tramite Tailscale"),
    ("Paired devices", "Dispositivi abbinati"),
    ("Pair device", "Abbina dispositivo"),
    ("Process transcripts from the phone", "Elabora le trascrizioni del telefono"),
    ("If the phone cannot connect, allow this port only on the Tailscale interface in Windows Firewall.", "Se il telefono non riesce a connettersi, consenti questa porta solo sull'interfaccia Tailscale in Windows Firewall."),
    ("Pairing code expires in five minutes", "Il codice di abbinamento scade tra cinque minuti"),
    ("Pairing payload", "Dati di abbinamento"),
    ("Pairing QR code", "Codice QR di abbinamento"),
    ("No Tailscale address", "Nessun indirizzo Tailscale"),
    ("Remote listener unavailable", "Ricevitore remoto non disponibile"),
    ("Remote device store unavailable", "Archivio dei dispositivi remoti non disponibile"),
    ("Could not bind the Tailscale address and port", "Impossibile usare l'indirizzo e la porta Tailscale"),
];

#[rustfmt::skip]
pub(super) const DUTCH: &[(&str, &str)] = &[
    ("Confirm remove", "Verwijderen bevestigen"),
    ("Remove…", "Verwijderen…"),
    ("Remote dictation", "Dictatie op afstand"),
    ("Dictate from a paired phone over Tailscale", "Dicteer vanaf een gekoppelde telefoon via Tailscale"),
    ("Paired devices", "Gekoppelde apparaten"),
    ("Pair device", "Apparaat koppelen"),
    ("Process transcripts from the phone", "Transcripten van de telefoon verwerken"),
    ("If the phone cannot connect, allow this port only on the Tailscale interface in Windows Firewall.", "Als de telefoon geen verbinding kan maken, sta deze poort dan alleen toe op de Tailscale-interface in Windows Firewall."),
    ("Pairing code expires in five minutes", "De koppelcode verloopt over vijf minuten"),
    ("Pairing payload", "Koppelgegevens"),
    ("Pairing QR code", "QR-code voor koppelen"),
    ("No Tailscale address", "Geen Tailscale-adres"),
    ("Remote listener unavailable", "Externe ontvanger niet beschikbaar"),
    ("Remote device store unavailable", "Opslag van externe apparaten niet beschikbaar"),
    ("Could not bind the Tailscale address and port", "Kan het Tailscale-adres en de poort niet openen"),
];
