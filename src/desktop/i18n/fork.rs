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
    ("Russian and English, with punctuation. A small download", ["Rosyjski i angielski, z interpunkcją. Mały plik", "俄语和英语，带标点。下载较小", "ロシア語と英語、句読点付き。ダウンロードは小さめ", "Russisch und Englisch, mit Satzzeichen. Ein kleiner Download", "Ruso e inglés, con puntuación. Una descarga pequeña", "Російська й англійська, з розділовими знаками. Мале завантаження"]),
    ("Kazakh, Russian, English and 18 more languages, with punctuation", ["Kazachski, rosyjski, angielski i 18 innych języków, z interpunkcją", "哈萨克语、俄语、英语及另外 18 种语言，带标点", "カザフ語、ロシア語、英語ほか18言語、句読点付き", "Kasachisch, Russisch, Englisch und 18 weitere Sprachen, mit Satzzeichen", "Kazajo, ruso, inglés y 18 idiomas más, con puntuación", "Казахська, російська, англійська та ще 18 мов, з розділовими знаками"]),
    ("Writes while you talk, in 25 European languages", ["Pisze, gdy mówisz, w 25 językach europejskich", "边说边写，支持 25 种欧洲语言", "話しながら書き起こし、ヨーロッパの25言語に対応", "Schreibt, während du sprichst, in 25 europäischen Sprachen", "Escribe mientras hablas, en 25 idiomas europeos", "Пише, поки ви говорите, 25 європейськими мовами"]),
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
    ("Russian and English, with punctuation. A small download", "Russe et anglais, avec ponctuation. Un petit téléchargement"),
    ("Kazakh, Russian, English and 18 more languages, with punctuation", "Kazakh, russe, anglais et 18 autres langues, avec ponctuation"),
    ("Writes while you talk, in 25 European languages", "Écrit pendant que vous parlez, en 25 langues européennes"),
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
    ("Russian and English, with punctuation. A small download", "Russo e inglês, com pontuação. Um download pequeno"),
    ("Kazakh, Russian, English and 18 more languages, with punctuation", "Cazaque, russo, inglês e mais 18 idiomas, com pontuação"),
    ("Writes while you talk, in 25 European languages", "Escreve enquanto você fala, em 25 idiomas europeus"),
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
    ("Russian and English, with punctuation. A small download", "Русский и английский, с пунктуацией. Небольшая загрузка"),
    ("Kazakh, Russian, English and 18 more languages, with punctuation", "Казахский, русский, английский и ещё 18 языков, с пунктуацией"),
    ("Writes while you talk, in 25 European languages", "Пишет, пока вы говорите, 25 европейских языков"),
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
    ("Russian and English, with punctuation. A small download", "Orosz és angol, írásjelekkel. Kis letöltés"),
    ("Kazakh, Russian, English and 18 more languages, with punctuation", "Kazah, orosz, angol és további 18 nyelv, írásjelekkel"),
    ("Writes while you talk, in 25 European languages", "Beszéd közben ír, 25 európai nyelven"),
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
    ("Russian and English, with punctuation. A small download", "Rusça ve İngilizce, noktalamalı. Küçük bir indirme"),
    ("Kazakh, Russian, English and 18 more languages, with punctuation", "Kazakça, Rusça, İngilizce ve 18 dil daha, noktalamalı"),
    ("Writes while you talk, in 25 European languages", "Siz konuşurken yazar, 25 Avrupa dilinde"),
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
    ("Russian and English, with punctuation. A small download", "Russo e inglese, con punteggiatura. Un download leggero"),
    ("Kazakh, Russian, English and 18 more languages, with punctuation", "Kazako, russo, inglese e altre 18 lingue, con punteggiatura"),
    ("Writes while you talk, in 25 European languages", "Scrive mentre parli, in 25 lingue europee"),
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
    ("Russian and English, with punctuation. A small download", "Russisch en Engels, met leestekens. Een kleine download"),
    ("Kazakh, Russian, English and 18 more languages, with punctuation", "Kazachs, Russisch, Engels en nog 18 talen, met leestekens"),
    ("Writes while you talk, in 25 European languages", "Schrijft terwijl je praat, in 25 Europese talen"),
];
