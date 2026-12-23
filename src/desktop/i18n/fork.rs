//! This fork's own model and sound strings, beside [`super::TRANSLATIONS`] and
//! every per-language table, so merges from official Hex leave them alone.
//! Not yet reviewed by native speakers.

/// Columns: Polish, Chinese (Simplified), Japanese, German, Spanish, Ukrainian.
#[rustfmt::skip]
pub(super) const TRANSLATIONS: &[(&str, [&str; 6])] = &[
    ("Pick a model to download, or use one already on this computer.", ["Wybierz model do pobrania lub użyj modelu już na tym komputerze.", "选择要下载的模型，或使用这台电脑上已有的模型。", "ダウンロードするモデルを選ぶか、このコンピューターにあるモデルを使います。", "Wähle ein Modell zum Herunterladen oder nutze eines auf diesem Computer.", "Elige un modelo para descargar o usa uno que ya esté en este ordenador.", "Виберіть модель для завантаження або скористайтеся наявною на цьому комп'ютері."]),
    ("25 European languages", ["25 języków europejskich", "25 种欧洲语言", "ヨーロッパの25言語", "25 europäische Sprachen", "25 idiomas europeos", "25 європейських мов"]),
    ("Russian, with punctuation", ["Rosyjski, z interpunkcją", "俄语，带标点", "ロシア語、句読点付き", "Russisch, mit Satzzeichen", "Ruso, con puntuación", "Російська, з розділовими знаками"]),
    ("Multilingual", ["Wielojęzyczny", "多语言", "多言語", "Mehrsprachig", "Multilingüe", "Багатомовна"]),
    ("Deep bubble", ["Głęboka bańka", "深沉气泡", "ディープバブル", "Tiefe Blase", "Burbuja grave", "Глибока бульбашка"]),
    ("Low, round bubbles that rise and sink", ["Niskie, okrągłe bańki, które wznoszą się i opadają", "低沉圆润、时升时沉的气泡", "浮かんでは沈む、低く丸い泡", "Tiefe, runde Blasen, die steigen und sinken", "Burbujas graves y redondas que suben y bajan", "Низькі, округлі бульбашки, що здіймаються й опускаються"]),
    ("Russian, Kazakh, Kyrgyz, Uzbek and English, without punctuation", ["Rosyjski, kazachski, kirgiski, uzbecki i angielski, bez interpunkcji", "俄语、哈萨克语、吉尔吉斯语、乌兹别克语和英语，无标点", "ロシア語、カザフ語、キルギス語、ウズベク語、英語。句読点なし", "Russisch, Kasachisch, Kirgisisch, Usbekisch und Englisch, ohne Satzzeichen", "Ruso, kazajo, kirguís, uzbeko e inglés, sin puntuación", "Російська, казахська, киргизька, узбецька та англійська, без розділових знаків"]),
];

#[rustfmt::skip]
pub(super) const FRENCH: &[(&str, &str)] = &[
    ("Pick a model to download, or use one already on this computer.", "Choisissez un modèle à télécharger ou utilisez-en un déjà sur cet ordinateur."),
    ("25 European languages", "25 langues européennes"),
    ("Russian, with punctuation", "Russe, avec ponctuation"),
    ("Multilingual", "Multilingue"),
    ("Deep bubble", "Bulle grave"),
    ("Low, round bubbles that rise and sink", "Des bulles graves et rondes qui montent et descendent"),
    ("Russian, Kazakh, Kyrgyz, Uzbek and English, without punctuation", "Russe, kazakh, kirghiz, ouzbek et anglais, sans ponctuation"),
];

#[rustfmt::skip]
pub(super) const PORTUGUESE: &[(&str, &str)] = &[
    ("Pick a model to download, or use one already on this computer.", "Escolha um modelo para baixar ou use um que já está neste computador."),
    ("25 European languages", "25 idiomas europeus"),
    ("Russian, with punctuation", "Russo, com pontuação"),
    ("Multilingual", "Multilíngue"),
    ("Deep bubble", "Bolha grave"),
    ("Low, round bubbles that rise and sink", "Bolhas graves e redondas que sobem e descem"),
    ("Russian, Kazakh, Kyrgyz, Uzbek and English, without punctuation", "Russo, cazaque, quirguiz, uzbeque e inglês, sem pontuação"),
];

#[rustfmt::skip]
pub(super) const RUSSIAN: &[(&str, &str)] = &[
    ("Pick a model to download, or use one already on this computer.", "Выберите модель для загрузки или используйте уже имеющуюся на этом компьютере."),
    ("25 European languages", "25 европейских языков"),
    ("Russian, with punctuation", "Русский, с пунктуацией"),
    ("Multilingual", "Многоязычная"),
    ("Deep bubble", "Глубокий пузырь"),
    ("Low, round bubbles that rise and sink", "Низкие, круглые пузыри, которые всплывают и тонут"),
    ("Russian, Kazakh, Kyrgyz, Uzbek and English, without punctuation", "Русский, казахский, кыргызский, узбекский и английский, без пунктуации"),
];

#[rustfmt::skip]
pub(super) const HUNGARIAN: &[(&str, &str)] = &[
    ("Pick a model to download, or use one already on this computer.", "Válasszon letöltendő modellt, vagy használjon egy már a számítógépen lévőt."),
    ("25 European languages", "25 európai nyelv"),
    ("Russian, with punctuation", "Orosz, írásjelekkel"),
    ("Multilingual", "Többnyelvű"),
    ("Deep bubble", "Mély buborék"),
    ("Low, round bubbles that rise and sink", "Mély, kerek buborékok, amelyek emelkednek és süllyednek"),
    ("Russian, Kazakh, Kyrgyz, Uzbek and English, without punctuation", "Orosz, kazah, kirgiz, üzbég és angol, írásjelek nélkül"),
];

#[rustfmt::skip]
pub(super) const TURKISH: &[(&str, &str)] = &[
    ("Pick a model to download, or use one already on this computer.", "İndirilecek bir model seçin veya bu bilgisayarda zaten olan birini kullanın."),
    ("25 European languages", "25 Avrupa dili"),
    ("Russian, with punctuation", "Rusça, noktalamalı"),
    ("Multilingual", "Çok dilli"),
    ("Deep bubble", "Derin baloncuk"),
    ("Low, round bubbles that rise and sink", "Yükselip alçalan pes, yuvarlak baloncuklar"),
    ("Russian, Kazakh, Kyrgyz, Uzbek and English, without punctuation", "Rusça, Kazakça, Kırgızca, Özbekçe ve İngilizce, noktalamasız"),
];

#[rustfmt::skip]
pub(super) const ITALIAN: &[(&str, &str)] = &[
    ("Pick a model to download, or use one already on this computer.", "Scegli un modello da scaricare o usane uno già presente su questo computer."),
    ("25 European languages", "25 lingue europee"),
    ("Russian, with punctuation", "Russo, con punteggiatura"),
    ("Multilingual", "Multilingue"),
    ("Deep bubble", "Bolla profonda"),
    ("Low, round bubbles that rise and sink", "Bolle basse e rotonde che salgono e scendono"),
    ("Russian, Kazakh, Kyrgyz, Uzbek and English, without punctuation", "Russo, kazako, kirghiso, uzbeko e inglese, senza punteggiatura"),
];

#[rustfmt::skip]
pub(super) const DUTCH: &[(&str, &str)] = &[
    ("Pick a model to download, or use one already on this computer.", "Kies een model om te downloaden of gebruik er een dat al op deze computer staat."),
    ("25 European languages", "25 Europese talen"),
    ("Russian, with punctuation", "Russisch, met leestekens"),
    ("Multilingual", "Meertalig"),
    ("Deep bubble", "Diepe bubbel"),
    ("Low, round bubbles that rise and sink", "Lage, ronde bubbels die stijgen en dalen"),
    ("Russian, Kazakh, Kyrgyz, Uzbek and English, without punctuation", "Russisch, Kazachs, Kirgizisch, Oezbeeks en Engels, zonder leestekens"),
];
