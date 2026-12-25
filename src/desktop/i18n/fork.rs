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
    ("GigaAM Multilingual v2 that writes IT terms in Latin letters when you pick Russian", ["GigaAM Multilingual v2, który zapisuje terminy IT alfabetem łacińskim, gdy wybierzesz rosyjski", "GigaAM Multilingual v2 的变体，选择俄语时用拉丁字母书写 IT 术语", "ロシア語を選ぶとIT用語をラテン文字で書くGigaAM Multilingual v2", "GigaAM Multilingual v2, das IT-Begriffe in lateinischer Schrift schreibt, wenn du Russisch wählst", "GigaAM Multilingual v2 que escribe los términos de informática en alfabeto latino cuando eliges ruso", "GigaAM Multilingual v2, що пише ІТ-терміни латиницею, коли вибрано російську"]),
    ("Russian and English, with IT terms in Latin letters. A small download", ["Rosyjski i angielski, z terminami IT zapisanymi alfabetem łacińskim. Mały plik", "俄语和英语，IT 术语用拉丁字母书写。下载较小", "ロシア語と英語、IT用語はラテン文字で表記。ダウンロードは小さめ", "Russisch und Englisch, mit IT-Begriffen in lateinischer Schrift. Ein kleiner Download", "Ruso e inglés, con los términos de informática en alfabeto latino. Una descarga pequeña", "Російська й англійська, ІТ-терміни латиницею. Мале завантаження"]),
    ("Like GigaAM-Dev, but it drops more words in English. A small download", ["Jak GigaAM-Dev, ale gubi więcej słów po angielsku. Mały plik", "与 GigaAM-Dev 类似，但英语漏词更多。下载较小", "GigaAM-Devと同様ですが、英語で抜ける単語が増えます。ダウンロードは小さめ", "Wie GigaAM-Dev, lässt aber im Englischen mehr Wörter aus. Ein kleiner Download", "Como GigaAM-Dev, pero omite más palabras en inglés. Una descarga pequeña", "Як GigaAM-Dev, але пропускає більше слів англійською. Мале завантаження"]),
    ("Kazakh mixed with Russian. For non-commercial use only", ["Kazachski przeplatany rosyjskim. Tylko do użytku niekomercyjnego", "夹杂俄语的哈萨克语。仅限非商业用途", "ロシア語が混ざるカザフ語。非商用利用のみ", "Kasachisch, mit Russisch gemischt. Nur für nicht kommerzielle Nutzung", "Kazajo mezclado con ruso. Solo para uso no comercial", "Казахська впереміш із російською. Лише для некомерційного використання"]),
    ("Whisper, tuned for Russian with English tech terms", ["Whisper dostrojony do rosyjskiego z angielskimi terminami technicznymi", "针对夹杂英语技术术语的俄语调优的 Whisper", "英語の技術用語が混ざるロシア語向けに調整したWhisper", "Whisper, auf Russisch mit englischen Fachbegriffen abgestimmt", "Whisper, ajustado para el ruso con términos técnicos en inglés", "Whisper, налаштований для російської з англійськими технічними термінами"]),
    ("Kazakh and Russian, and some English, without punctuation", ["Kazachski i rosyjski oraz trochę angielskiego, bez interpunkcji", "哈萨克语和俄语，略懂英语，无标点", "カザフ語とロシア語、英語も少し。句読点なし", "Kasachisch und Russisch, etwas Englisch, ohne Zeichensetzung", "Kazajo y ruso, y algo de inglés, sin puntuación", "Казахська й російська, трохи англійської, без розділових знаків"]),
    ("Whisper, tuned for Kazakh. For non-commercial use only", ["Whisper dostrojony do kazachskiego. Tylko do użytku niekomercyjnego", "针对哈萨克语调优的 Whisper。仅限非商业用途", "カザフ語向けに調整したWhisper。非商用利用のみ", "Whisper, auf Kasachisch abgestimmt. Nur für nicht kommerzielle Nutzung", "Whisper, ajustado para el kazajo. Solo para uso no comercial", "Whisper, налаштований для казахської. Лише для некомерційного використання"]),
    ("The full-size Whisper, tuned for Kazakh. A big download", ["Pełny Whisper dostrojony do kazachskiego. Duży plik", "针对哈萨克语调优的完整版 Whisper。下载较大", "カザフ語向けに調整したフルサイズのWhisper。ダウンロードは大きめ", "Das Whisper in voller Größe, auf Kasachisch abgestimmt. Ein großer Download", "El Whisper completo, ajustado para el kazajo. Una descarga grande", "Повний Whisper, налаштований для казахської. Велике завантаження"]),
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
    ("GigaAM Multilingual v2 that writes IT terms in Latin letters when you pick Russian", "GigaAM Multilingual v2 qui écrit les termes informatiques en alphabet latin quand vous choisissez le russe"),
    ("Russian and English, with IT terms in Latin letters. A small download", "Russe et anglais, avec les termes informatiques en alphabet latin. Un petit téléchargement"),
    ("Like GigaAM-Dev, but it drops more words in English. A small download", "Comme GigaAM-Dev, mais il oublie plus de mots en anglais. Un petit téléchargement"),
    ("Kazakh mixed with Russian. For non-commercial use only", "Kazakh mêlé de russe. Pour un usage non commercial uniquement"),
    ("Whisper, tuned for Russian with English tech terms", "Whisper, adapté au russe avec des termes techniques anglais"),
    ("Kazakh and Russian, and some English, without punctuation", "Kazakh et russe, et un peu d'anglais, sans ponctuation"),
    ("Whisper, tuned for Kazakh. For non-commercial use only", "Whisper, adapté au kazakh. Pour un usage non commercial uniquement"),
    ("The full-size Whisper, tuned for Kazakh. A big download", "Le Whisper complet, adapté au kazakh. Un gros téléchargement"),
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
    ("GigaAM Multilingual v2 that writes IT terms in Latin letters when you pick Russian", "GigaAM Multilingual v2 que escreve termos de TI em alfabeto latino quando você escolhe russo"),
    ("Russian and English, with IT terms in Latin letters. A small download", "Russo e inglês, com termos de TI em alfabeto latino. Um download pequeno"),
    ("Like GigaAM-Dev, but it drops more words in English. A small download", "Como o GigaAM-Dev, mas omite mais palavras em inglês. Um download pequeno"),
    ("Kazakh mixed with Russian. For non-commercial use only", "Cazaque misturado com russo. Somente para uso não comercial"),
    ("Whisper, tuned for Russian with English tech terms", "Whisper, ajustado para o russo com termos técnicos em inglês"),
    ("Kazakh and Russian, and some English, without punctuation", "Cazaque e russo, e um pouco de inglês, sem pontuação"),
    ("Whisper, tuned for Kazakh. For non-commercial use only", "Whisper, ajustado para o cazaque. Somente para uso não comercial"),
    ("The full-size Whisper, tuned for Kazakh. A big download", "O Whisper completo, ajustado para o cazaque. Um download grande"),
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
    ("GigaAM Multilingual v2 that writes IT terms in Latin letters when you pick Russian", "GigaAM Multilingual v2, которая пишет IT-термины латиницей, если выбран русский"),
    ("Russian and English, with IT terms in Latin letters. A small download", "Русский и английский, IT-термины латиницей. Небольшая загрузка"),
    ("Like GigaAM-Dev, but it drops more words in English. A small download", "Как GigaAM-Dev, но чаще теряет слова в английском. Небольшая загрузка"),
    ("Kazakh mixed with Russian. For non-commercial use only", "Казахский вперемешку с русским. Только для некоммерческого использования"),
    ("Whisper, tuned for Russian with English tech terms", "Whisper, дообученный на русском с английскими IT-терминами"),
    ("Kazakh and Russian, and some English, without punctuation", "Казахский и русский, немного английского, без пунктуации"),
    ("Whisper, tuned for Kazakh. For non-commercial use only", "Whisper, дообученный на казахском. Только для некоммерческого использования"),
    ("The full-size Whisper, tuned for Kazakh. A big download", "Полный Whisper, дообученный на казахском. Большая загрузка"),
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
    ("GigaAM Multilingual v2 that writes IT terms in Latin letters when you pick Russian", "GigaAM Multilingual v2, amely latin betűkkel írja az informatikai kifejezéseket, ha az oroszt választod"),
    ("Russian and English, with IT terms in Latin letters. A small download", "Orosz és angol, az informatikai kifejezések latin betűkkel. Kis letöltés"),
    ("Like GigaAM-Dev, but it drops more words in English. A small download", "Mint a GigaAM-Dev, de angolul több szót hagy ki. Kis letöltés"),
    ("Kazakh mixed with Russian. For non-commercial use only", "Orosszal kevert kazah. Csak nem kereskedelmi használatra"),
    ("Whisper, tuned for Russian with English tech terms", "Angol szakszavakkal kevert oroszra hangolt Whisper"),
    ("Kazakh and Russian, and some English, without punctuation", "Kazah és orosz, valamennyi angol, írásjelek nélkül"),
    ("Whisper, tuned for Kazakh. For non-commercial use only", "Kazah nyelvre hangolt Whisper. Csak nem kereskedelmi használatra"),
    ("The full-size Whisper, tuned for Kazakh. A big download", "A teljes méretű Whisper, kazah nyelvre hangolva. Nagy letöltés"),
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
    ("GigaAM Multilingual v2 that writes IT terms in Latin letters when you pick Russian", "Rusçayı seçtiğinizde BT terimlerini Latin harfleriyle yazan GigaAM Multilingual v2"),
    ("Russian and English, with IT terms in Latin letters. A small download", "Rusça ve İngilizce, BT terimleri Latin harfleriyle. Küçük bir indirme"),
    ("Like GigaAM-Dev, but it drops more words in English. A small download", "GigaAM-Dev gibi, ama İngilizcede daha çok kelime atlar. Küçük bir indirme"),
    ("Kazakh mixed with Russian. For non-commercial use only", "Rusçayla karışık Kazakça. Yalnızca ticari olmayan kullanım için"),
    ("Whisper, tuned for Russian with English tech terms", "İngilizce teknik terimler içeren Rusçaya uyarlanmış Whisper"),
    ("Kazakh and Russian, and some English, without punctuation", "Kazakça ve Rusça, biraz da İngilizce, noktalama işaretleri olmadan"),
    ("Whisper, tuned for Kazakh. For non-commercial use only", "Kazakçaya uyarlanmış Whisper. Yalnızca ticari olmayan kullanım için"),
    ("The full-size Whisper, tuned for Kazakh. A big download", "Kazakçaya uyarlanmış tam boy Whisper. Büyük bir indirme"),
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
    ("GigaAM Multilingual v2 that writes IT terms in Latin letters when you pick Russian", "GigaAM Multilingual v2 che scrive i termini informatici in caratteri latini quando scegli il russo"),
    ("Russian and English, with IT terms in Latin letters. A small download", "Russo e inglese, con i termini informatici in caratteri latini. Un download leggero"),
    ("Like GigaAM-Dev, but it drops more words in English. A small download", "Come GigaAM-Dev, ma in inglese salta più parole. Un download leggero"),
    ("Kazakh mixed with Russian. For non-commercial use only", "Kazako misto a russo. Solo per uso non commerciale"),
    ("Whisper, tuned for Russian with English tech terms", "Whisper, ottimizzato per il russo con termini tecnici inglesi"),
    ("Kazakh and Russian, and some English, without punctuation", "Kazako e russo, e un po' di inglese, senza punteggiatura"),
    ("Whisper, tuned for Kazakh. For non-commercial use only", "Whisper, ottimizzato per il kazako. Solo per uso non commerciale"),
    ("The full-size Whisper, tuned for Kazakh. A big download", "Il Whisper completo, ottimizzato per il kazako. Un download pesante"),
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
    ("GigaAM Multilingual v2 that writes IT terms in Latin letters when you pick Russian", "GigaAM Multilingual v2 die IT-termen in Latijnse letters schrijft als je Russisch kiest"),
    ("Russian and English, with IT terms in Latin letters. A small download", "Russisch en Engels, met IT-termen in Latijnse letters. Een kleine download"),
    ("Like GigaAM-Dev, but it drops more words in English. A small download", "Zoals GigaAM-Dev, maar laat in het Engels meer woorden weg. Een kleine download"),
    ("Kazakh mixed with Russian. For non-commercial use only", "Kazachs gemengd met Russisch. Alleen voor niet-commercieel gebruik"),
    ("Whisper, tuned for Russian with English tech terms", "Whisper, afgestemd op Russisch met Engelse vaktermen"),
    ("Kazakh and Russian, and some English, without punctuation", "Kazachs en Russisch, en wat Engels, zonder interpunctie"),
    ("Whisper, tuned for Kazakh. For non-commercial use only", "Whisper, afgestemd op het Kazachs. Alleen voor niet-commercieel gebruik"),
    ("The full-size Whisper, tuned for Kazakh. A big download", "De volledige Whisper, afgestemd op het Kazachs. Een grote download"),
];
