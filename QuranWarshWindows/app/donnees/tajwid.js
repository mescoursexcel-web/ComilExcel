// Leçons de tajwid (copie de QuranWarsh/app/src/main/assets/tajwid_warsh.json).
window.TAJWID = {
  "version": 1,
  "statut": "À faire valider par un enseignant qualifié en riwaya Warsh avant diffusion.",
  "avertissement": "Ces leçons présentent les règles de la riwaya Warsh ‘an Nâfi‘ par la voie d'Al-Azraq, celle du Mushaf de Médine en Warsh. Elles sont un support d'étude : rien ne remplace l'apprentissage auprès d'un maître qui écoute votre récitation (talaqqî). Les exemples sont tirés du texte officiel de l'application ; écoutez-les avec un récitateur Warsh.",
  "niveaux": [
    {"id": "debutant", "titre": "Débutant"},
    {"id": "intermediaire", "titre": "Intermédiaire"},
    {"id": "avance", "titre": "Avancé"}
  ],
  "lecons": [
    {
      "id": "riwaya",
      "niveau": "debutant",
      "titre": "La riwaya Warsh ‘an Nâfi‘",
      "titreAr": "رواية ورش عن نافع",
      "resume": "Qui sont Nâfi‘ et Warsh, et ce qui distingue cette lecture.",
      "sections": [
        {"titre": "Nâfi‘, l'imam de Médine", "texte": "Nâfi‘ ibn ‘Abd ar-Rahmân (mort en 169 de l'Hégire) est l'un des dix imams de la lecture du Coran. Il enseigna à Médine, et sa lecture est transmise principalement par deux rapporteurs : Qâlûn et Warsh."},
        {"titre": "Warsh", "texte": "‘Uthmân ibn Sa‘îd al-Misrî, surnommé Warsh (mort en 197 de l'Hégire), apprit la lecture auprès de Nâfi‘ à Médine puis l'enseigna en Égypte. La voie d'Al-Azraq, son élève, est celle du Mushaf de Médine en Warsh utilisé dans cette application. C'est la lecture la plus répandue en Afrique du Nord et de l'Ouest."},
        {"titre": "Ce qui change par rapport à Hafs", "texte": "Le texte est le même Coran, mais certaines prononciations diffèrent : prolongations plus longues, hamza souvent allégé (ibdâl, tashîl, naql), taqlîl et imâla, tarqîq de certains râ’, taghlîz de certains lâm. La numérotation des versets suit aussi le compte médinois : 6214 versets. Par exemple, Al-Fâtiha compte 7 versets sans la basmala."},
        {"titre": "Une seule riwaya à la fois", "texte": "On ne mélange jamais deux riwayas dans une même récitation. Celui qui lit en Warsh applique les règles de Warsh du début à la fin."}
      ],
      "exemples": [
        {"ref": "1:1", "mot": "الحمد لله", "note": "En Warsh, Al-Fâtiha commence au verset 1 par « al-hamdu lillâh » : la basmala est lue avant la sourate, mais n'est pas comptée comme un verset."},
        {"ref": "1:3", "mot": "ملك", "note": "Nâfi‘ lit « maliki » sans alif après le mîm."},
        {"ref": "2:3", "mot": "يومنون", "note": "Hamza allégé : « yûminûn ». Ce point est étudié dans la leçon sur le hamza."}
      ],
      "questions": [
        {"q": "De qui Warsh a-t-il appris la lecture ?", "choix": ["De Nâfi‘ à Médine", "De Hafs à Koufa", "De Qâlûn en Égypte"], "bonne": 0, "explication": "Warsh a appris la lecture de l'imam Nâfi‘ à Médine."},
        {"q": "Combien de versets compte le Coran selon le compte suivi par ce Mushaf ?", "choix": ["6236", "6214", "6666"], "bonne": 1, "explication": "Le Mushaf Warsh de Médine suit le compte médinois : 6214 versets."},
        {"q": "Dans ce Mushaf, quel est le premier verset d'Al-Fâtiha ?", "choix": ["La basmala", "« al-hamdu lillâhi rabbi l-‘âlamîn »", "« iyyâka na‘budu »"], "bonne": 1, "explication": "La basmala est récitée avant la sourate mais n'est pas comptée comme verset."},
        {"q": "Peut-on passer de Warsh à Hafs au milieu d'une récitation ?", "choix": ["Oui, librement", "Non, on garde une seule riwaya", "Seulement en fin de sourate"], "bonne": 1, "explication": "On ne mélange pas les riwayas : on applique les règles de Warsh du début à la fin."}
      ]
    },
    {
      "id": "signes",
      "niveau": "debutant",
      "titre": "Lire le Mushaf Warsh : les signes",
      "titreAr": "علامات الضبط في المصحف",
      "resume": "Repérer les signes du Mushaf qui guident la récitation.",
      "sections": [
        {"titre": "Le numéro de verset", "texte": "Chaque verset se termine par son numéro dans un cercle décoré. Ce numéro suit le compte médinois de Warsh."},
        {"titre": "Petits wâw et yâ’ après une lettre", "texte": "Un petit wâw (ۥ) ou un petit yâ’ (ۦ) écrit après une lettre indique une prolongation à prononcer en liaison, même s'il n'est pas écrit en grand : par exemple après le hâ’ de « lahu » (لَهُۥ) ou le mîm du pluriel devant un hamza (عَلَيْهِمُۥٓ)."},
        {"titre": "Le signe de prolongation", "texte": "Le signe ٓ placé sur une lettre de prolongation annonce une prolongation longue (prolongation liée au hamza ou au sukûn), étudiée dans les leçons sur les mudûd."},
        {"titre": "Le point sous une lettre", "texte": "Un point rond placé sous la lettre qui précède l'alif ou le yâ’ final, comme dans مُوس۪ىٰ ou اَلنَّصَٰر۪ىٰ, signale la taqlîl (ou l'imâla) : la voyelle est inclinée vers le « è »."},
        {"titre": "Les signes ۞, ۩ et ۖ", "texte": "۞ marque les divisions du hizb ; ۩ marque un lieu de prosternation de récitation ; ۖ indique un endroit où l'on peut s'arrêter. On ne s'arrête jamais au milieu d'un mot."}
      ],
      "exemples": [
        {"ref": "2:5", "mot": "عليهم انذرتهم", "note": "Le petit wâw après le mîm (عَلَيْهِمُۥٓ) : on prolonge le mîm du pluriel devant le hamza."},
        {"ref": "2:50", "mot": "موسي", "note": "Le point sous le sîn de مُوس۪ىٰ signale la taqlîl."},
        {"ref": "54:6", "mot": "الداع الي", "note": "Le petit yâ’ après اُ۬لدَّاعِۦٓ : en liaison, on prononce un yâ’ qui n'est pas écrit en grand."}
      ],
      "questions": [
        {"q": "Que signale le petit wâw dans عَلَيْهِمُۥٓ ?", "choix": ["Une lettre à ne pas prononcer", "Une prolongation à prononcer en liaison", "Un arrêt obligatoire"], "bonne": 1, "explication": "Le petit wâw indique un wâw de prolongation qui se prononce en liaison."},
        {"q": "Que signale un point rond sous la lettre dans مُوس۪ىٰ ?", "choix": ["La taqlîl (voyelle inclinée)", "Un hamza", "Un arrêt"], "bonne": 0, "explication": "Ce point signale la taqlîl : la voyelle est inclinée vers le « è »."},
        {"q": "Que marque le signe ۞ ?", "choix": ["Une prosternation", "Les divisions du hizb", "La fin d'une sourate"], "bonne": 1, "explication": "۞ marque les divisions du hizb ; ۩ marque une prosternation."},
        {"q": "Peut-on s'arrêter au milieu d'un mot ?", "choix": ["Oui, si l'on manque de souffle", "Non, jamais"], "bonne": 1, "explication": "On ne s'arrête jamais au milieu d'un mot : on reprend plutôt un peu avant."}
      ]
    },
    {
      "id": "noun",
      "niveau": "debutant",
      "titre": "Le nûn sâkin et le tanwîn",
      "titreAr": "أحكام النون الساكنة والتنوين",
      "resume": "Izhâr, idghâm, iqlâb et ikhfâ’ : quatre règles selon la lettre qui suit.",
      "sections": [
        {"titre": "Al-izhâr (prononciation claire)", "texte": "Devant les six lettres de la gorge (ء ه ع ح غ خ), le nûn sâkin ou le tanwîn se prononce clairement, sans nasalisation prolongée."},
        {"titre": "Al-idghâm (assimilation)", "texte": "Devant ي ر م ل و ن, le nûn s'assimile à la lettre suivante. Avec ghunna (nasalisation de deux temps) devant ي ن م و ; sans ghunna devant ل et ر. L'idghâm ne se fait qu'entre deux mots."},
        {"titre": "Al-iqlâb (conversion)", "texte": "Devant ب, le nûn ou le tanwîn devient un mîm caché avec ghunna. Le Mushaf l'indique par un petit mîm."},
        {"titre": "Al-ikhfâ’ (dissimulation)", "texte": "Devant les quinze autres lettres, le nûn est prononcé de façon cachée, entre clarté et assimilation, avec une ghunna de deux temps."},
        {"titre": "En Warsh", "texte": "Ces règles sont les mêmes qu'en Hafs. Attention seulement au naql : quand le hamza qui suit perd sa voyelle au profit du nûn (مَنَ اٰمَنَ), il n'y a plus de nûn sâkin devant un hamza."}
      ],
      "exemples": [
        {"ref": "4:26", "mot": "عليم حكيم", "note": "Izhâr : tanwîn devant ح."},
        {"ref": "2:22", "mot": "من مثله", "note": "Idghâm avec ghunna : nûn devant م."},
        {"ref": "2:229", "mot": "ومن يفعل", "note": "Idghâm avec ghunna : nûn devant ي."},
        {"ref": "2:4", "mot": "من ربهم", "note": "Idghâm sans ghunna : nûn devant ر."},
        {"ref": "2:50", "mot": "من بعده", "note": "Iqlâb : nûn devant ب, signalé par le petit mîm."},
        {"ref": "2:20", "mot": "من قبلكم", "note": "Ikhfâ’ : nûn devant ق."}
      ],
      "questions": [
        {"q": "Quelle règle s'applique dans مِن قَبْلِكُمْ ?", "choix": ["Izhâr", "Ikhfâ’", "Iqlâb"], "bonne": 1, "explication": "Le ق fait partie des quinze lettres de l'ikhfâ’."},
        {"q": "Devant quelle lettre se fait l'iqlâb ?", "choix": ["ب", "م", "ل"], "bonne": 0, "explication": "Devant ب, le nûn devient un mîm caché avec ghunna."},
        {"q": "Dans مِّن رَّبِّهِمْ, l'idghâm se fait…", "choix": ["avec ghunna", "sans ghunna"], "bonne": 1, "explication": "Devant ر et ل, l'idghâm se fait sans ghunna."},
        {"q": "Quelle règle s'applique dans عَلِيمٌ حَكِيمٞ ?", "choix": ["Izhâr", "Idghâm", "Ikhfâ’"], "bonne": 0, "explication": "Le ح est une lettre de la gorge : izhâr.", "ref": "4:26"},
        {"q": "Combien de temps dure la ghunna ?", "choix": ["Un temps", "Deux temps", "Six temps"], "bonne": 1, "explication": "La ghunna dure environ deux temps."}
      ]
    },
    {
      "id": "mim",
      "niveau": "debutant",
      "titre": "Le mîm sâkin et la silat mîm al-jam‘",
      "titreAr": "أحكام الميم الساكنة وصلة ميم الجمع",
      "resume": "Trois règles du mîm sâkin, et la prolongation du mîm du pluriel propre à Warsh.",
      "sections": [
        {"titre": "Ikhfâ’ shafawî", "texte": "Devant ب, le mîm sâkin est caché avec ghunna (les lèvres se ferment légèrement)."},
        {"titre": "Idghâm mithlayn", "texte": "Devant un autre م, les deux mîm se fondent en un mîm accentué avec ghunna."},
        {"titre": "Izhâr shafawî", "texte": "Devant toutes les autres lettres, le mîm se prononce clairement. On veille particulièrement à la clarté devant و et ف."},
        {"titre": "Silat mîm al-jam‘ chez Warsh", "texte": "Le mîm du pluriel (هُمْ, كُمْ, تُمْ) suivi d'un hamza de coupure (hamzat qat‘) reçoit en Warsh une damma suivie d'un wâw de prolongation : عَلَيْهِمُۥٓ ءَآنذَرْتَهُمْ se lit « ‘alayhimû a’andhartahum ». Cette prolongation se fait sur six temps, comme une prolongation séparée (munfasil). Devant une autre lettre que le hamza, le mîm reste sâkin."}
      ],
      "exemples": [
        {"ref": "105:4", "mot": "ترميهم بحجاره", "note": "Ikhfâ’ shafawî : mîm devant ب."},
        {"ref": "2:19", "mot": "لهم مشوا", "note": "Idghâm mithlayn : mîm devant م."},
        {"ref": "2:19", "mot": "عليهم قاموا", "note": "Izhâr shafawî, et pas de silat mîm : la lettre suivante n'est pas un hamza."},
        {"ref": "2:5", "mot": "عليهم انذرتهم", "note": "Silat mîm al-jam‘ : le mîm est suivi d'un hamza, il est prolongé."},
        {"ref": "2:12", "mot": "لهم امنوا", "note": "Silat mîm al-jam‘ devant le hamza de ءَامِنُواْ."}
      ],
      "questions": [
        {"q": "En Warsh, quand prolonge-t-on le mîm du pluriel ?", "choix": ["Toujours", "Devant un hamza de coupure", "Jamais"], "bonne": 1, "explication": "Warsh prolonge le mîm du pluriel seulement devant un hamza de coupure."},
        {"q": "Dans عَلَيْهِمْ قَامُواْ, faut-il prolonger le mîm ?", "choix": ["Oui", "Non"], "bonne": 1, "explication": "Le ق n'est pas un hamza : le mîm reste sâkin.", "ref": "2:19"},
        {"q": "Quelle règle s'applique dans تَرْمِيهِم بِحِجَارَةٖ ?", "choix": ["Ikhfâ’ shafawî", "Izhâr shafawî", "Idghâm mithlayn"], "bonne": 0, "explication": "Mîm sâkin devant ب : ikhfâ’ shafawî."},
        {"q": "Combien de temps dure la silat mîm al-jam‘ devant un hamza ?", "choix": ["Deux temps", "Quatre temps", "Six temps"], "bonne": 2, "explication": "Elle suit la prolongation séparée de Warsh : six temps."}
      ]
    },
    {
      "id": "mudud",
      "niveau": "intermediaire",
      "titre": "Les prolongations (al-mudûd)",
      "titreAr": "المدود",
      "resume": "Prolongation naturelle, liée, séparée, obligatoire et due à l'arrêt : leurs durées en Warsh.",
      "sections": [
        {"titre": "Les lettres de prolongation", "texte": "L'alif précédé d'une fatha, le wâw sâkin précédé d'une damma et le yâ’ sâkin précédé d'une kasra. La prolongation se mesure en temps (harakât)."},
        {"titre": "Madd tabî‘î (naturel) : 2 temps", "texte": "La lettre de prolongation n'est suivie ni d'un hamza ni d'un sukûn : on prolonge deux temps."},
        {"titre": "Madd muttasil (lié) : 6 temps", "texte": "Le hamza suit la lettre de prolongation dans le même mot (اَ۬لسَّمَآءِ). Warsh, par la voie d'Al-Azraq, le prolonge de six temps."},
        {"titre": "Madd munfasil (séparé) : 6 temps", "texte": "La lettre de prolongation termine un mot et le hamza commence le mot suivant (بِمَآ أُنزِلَ). Chez Warsh aussi : six temps. Il en va de même pour la silat mîm al-jam‘ et la silat du hâ’ devant un hamza."},
        {"titre": "Madd lâzim (obligatoire) : 6 temps", "texte": "Un sukûn permanent suit la lettre de prolongation, dans un mot (اَ۬لضَّآلِّينَ, دَآبَّةٖ) ou dans les lettres isolées en tête de sourate (أَلَٓمِّٓ). Six temps pour tous les lecteurs."},
        {"titre": "Madd ‘âridh li-s-sukûn : 2, 4 ou 6 temps", "texte": "Quand on s'arrête sur un mot dont l'avant-dernière lettre est une lettre de prolongation (اَ۬لْعَٰلَمِينَ), le sukûn de l'arrêt permet 2, 4 ou 6 temps. On garde la même durée tout au long de la récitation."}
      ],
      "exemples": [
        {"ref": "2:18", "mot": "السماء", "note": "Madd muttasil : six temps."},
        {"ref": "2:3", "mot": "بما انزل", "note": "Madd munfasil : six temps chez Warsh."},
        {"ref": "1:7", "mot": "الضالين", "note": "Madd lâzim : six temps."},
        {"ref": "2:1", "mot": "الم", "note": "Madd lâzim des lettres isolées : lâm et mîm se prolongent de six temps."},
        {"ref": "1:1", "mot": "العلمين", "note": "À l'arrêt : madd ‘âridh li-s-sukûn, 2, 4 ou 6 temps."}
      ],
      "questions": [
        {"q": "Combien de temps dure le madd munfasil chez Warsh (voie d'Al-Azraq) ?", "choix": ["2 temps", "4 temps", "6 temps"], "bonne": 2, "explication": "Warsh, par Al-Azraq, prolonge le munfasil de six temps."},
        {"q": "Dans اَ۬لسَّمَآءِ, de quelle prolongation s'agit-il ?", "choix": ["Madd tabî‘î", "Madd muttasil", "Madd munfasil"], "bonne": 1, "explication": "Le hamza suit l'alif dans le même mot : madd muttasil."},
        {"q": "Quelle est la durée du madd lâzim ?", "choix": ["2 temps", "6 temps", "Au choix"], "bonne": 1, "explication": "Le madd lâzim se prolonge de six temps pour tous les lecteurs."},
        {"q": "À l'arrêt sur اَ۬لْعَٰلَمِينَ, quelles durées sont permises ?", "choix": ["2 temps seulement", "2, 4 ou 6 temps", "6 temps seulement"], "bonne": 1, "explication": "C'est un madd ‘âridh li-s-sukûn : 2, 4 ou 6 temps."},
        {"q": "Quelle prolongation dans بِمَآ أُنزِلَ ?", "choix": ["Madd munfasil", "Madd lâzim", "Madd badal"], "bonne": 0, "explication": "La lettre de prolongation termine le mot et le hamza commence le suivant.", "ref": "2:3"}
      ]
    },
    {
      "id": "badal",
      "niveau": "intermediaire",
      "titre": "Madd al-badal et madd al-lîn",
      "titreAr": "مد البدل ومد اللين",
      "resume": "Deux prolongations caractéristiques de Warsh.",
      "sections": [
        {"titre": "Madd al-badal", "texte": "Le hamza précède la lettre de prolongation : ءَا (ءَامَنُواْ), إِي (إِيمَٰن), أُو (أُوتُواْ). Chez la plupart des lecteurs, on ne prolonge que deux temps ; Warsh, par Al-Azraq, permet trois durées : 2 temps (qasr), 4 temps (tawassut) ou 6 temps (ishbâ‘). On choisit une durée et on la garde."},
        {"titre": "Quelques mots exclus", "texte": "Certains mots ne reçoivent pas la prolongation du badal, par exemple إِسْرَآءِيلَ. Votre enseignant vous indiquera la liste complète."},
        {"titre": "Madd al-lîn suivi d'un hamza", "texte": "Un wâw ou un yâ’ sâkin précédé d'une fatha (lettre de lîn) et suivi d'un hamza dans le même mot, comme شَےْءٖ ou سَوْءَٰتِهِمَا : Warsh le prolonge de 4 temps (tawassut) ou 6 temps (ishbâ‘), même sans arrêt."},
        {"titre": "Cohérence", "texte": "Les durées choisies pour le badal et le lîn doivent être cohérentes entre elles et constantes dans toute la récitation, selon ce qu'enseigne votre maître."}
      ],
      "exemples": [
        {"ref": "2:13", "mot": "ءامنوا", "note": "Madd al-badal : hamza puis alif."},
        {"ref": "2:147", "mot": "شيء", "note": "Madd al-lîn suivi d'un hamza : 4 ou 6 temps."},
        {"ref": "7:26", "mot": "سوءتهما", "note": "Lettre de lîn (wâw) suivie d'un hamza dans le mot."}
      ],
      "questions": [
        {"q": "Dans ءَامَنُواْ, quelle prolongation suit le hamza ?", "choix": ["Madd al-badal", "Madd muttasil", "Madd lâzim"], "bonne": 0, "explication": "Le hamza précède la lettre de prolongation : madd al-badal."},
        {"q": "Quelles durées Warsh permet-il pour le madd al-badal ?", "choix": ["2 temps seulement", "2, 4 ou 6 temps", "6 temps seulement"], "bonne": 1, "explication": "Qasr, tawassut ou ishbâ‘ : 2, 4 ou 6 temps."},
        {"q": "Dans شَےْءٖ, quelle durée Warsh donne-t-il au yâ’ ?", "choix": ["Aucune prolongation", "4 ou 6 temps", "2 temps"], "bonne": 1, "explication": "Lettre de lîn suivie d'un hamza : tawassut ou ishbâ‘."},
        {"q": "Peut-on changer de durée de badal au milieu de la récitation ?", "choix": ["Oui", "Non, on garde la même"], "bonne": 1, "explication": "On garde une durée constante tout au long de la récitation."}
      ]
    },
    {
      "id": "hamza",
      "niveau": "intermediaire",
      "titre": "Le hamza chez Warsh",
      "titreAr": "الهمز عند ورش",
      "resume": "Ibdâl et tashîl : comment Warsh allège le hamza.",
      "sections": [
        {"titre": "Ibdâl du hamza sâkin", "texte": "Quand le hamza sâkin est la première lettre de la racine (fâ’ al-kalima), Warsh le remplace par la lettre de prolongation correspondant à la voyelle qui précède : يُؤْمِنُونَ devient يُومِنُونَ (« yûminûn »), يَأْتِ devient يَاتِ, تَأْخُذُهُ devient تَاخُذُهُۥ. Le Mushaf Warsh écrit directement la forme lue. Il existe quelques exceptions que l'enseignant précise."},
        {"titre": "Deux hamza dans un même mot", "texte": "Quand deux hamza se suivent dans un même mot, comme dans ءَآنذَرْتَهُمْ, Warsh allège le second : soit par tashîl (prononciation entre le hamza et l'alif), soit par ibdâl en alif de prolongation, prolongé alors de six temps à cause du sukûn qui suit."},
        {"titre": "Écouter avant de lire", "texte": "Le tashîl ne s'apprend correctement qu'à l'oreille : écoutez plusieurs fois l'exemple, puis répétez-le devant votre enseignant."}
      ],
      "exemples": [
        {"ref": "2:3", "mot": "يومنون", "note": "Ibdâl : le hamza sâkin devient wâw de prolongation."},
        {"ref": "2:43", "mot": "اتامرون", "note": "Ibdâl : « a-ta’murûna » devient « atâmurûna »."},
        {"ref": "2:254", "mot": "تاخذه", "note": "Ibdâl : le hamza sâkin devient alif."},
        {"ref": "2:5", "mot": "انذرتهم", "note": "Deux hamza dans un mot : tashîl ou ibdâl du second."}
      ],
      "questions": [
        {"q": "Comment Warsh lit-il يُؤْمِنُونَ ?", "choix": ["yu’minûn (hamza prononcé)", "yûminûn (wâw de prolongation)", "yamanûn"], "bonne": 1, "explication": "Ibdâl : le hamza sâkin devient un wâw de prolongation."},
        {"q": "Dans ءَآنذَرْتَهُمْ, que fait Warsh du second hamza ?", "choix": ["Il le prononce pleinement", "Tashîl ou ibdâl", "Il le supprime avec sa voyelle"], "bonne": 1, "explication": "Warsh allège le second hamza par tashîl ou ibdâl."},
        {"q": "En cas d'ibdâl du second hamza de ءَآنذَرْتَهُمْ, combien de temps dure la prolongation ?", "choix": ["2 temps", "6 temps"], "bonne": 1, "explication": "L'alif est suivi d'un sukûn : prolongation de six temps."},
        {"q": "Quelle forme le Mushaf Warsh écrit-il dans 2:43 ?", "choix": ["أَتَأْمُرُونَ", "أَتَامُرُونَ"], "bonne": 1, "explication": "Le Mushaf écrit directement la forme lue par Warsh.", "ref": "2:43"}
      ]
    },
    {
      "id": "naql",
      "niveau": "intermediaire",
      "titre": "An-naql (le transfert de voyelle)",
      "titreAr": "النقل",
      "resume": "La voyelle du hamza passe à la lettre sâkina qui le précède.",
      "sections": [
        {"titre": "La règle", "texte": "Quand un mot se termine par une lettre sâkina (autre qu'une lettre de prolongation) et que le mot suivant commence par un hamza, Warsh transfère la voyelle du hamza sur cette lettre et ne prononce plus le hamza. قَدْ أَفْلَحَ se lit « qada flaha » : le Mushaf l'écrit قَدَ اَفْلَحَ."},
        {"titre": "Avec l'article al-", "texte": "Le lâm de l'article (al-) est aussi concerné : الْأَرْض se lit « al-ardh » avec la voyelle du hamza portée par le lâm (اَ۬لَارْضِ), de même اَ۬لَاخِرَةِ et اَ۬لَابْتَرُ."},
        {"titre": "Le nûn et le tanwîn", "texte": "Le naql touche aussi le nûn sâkin et le tanwîn : مَنْ ءَامَنَ se lit « mana âmana » (مَنَ اٰمَنَ). Il n'y a alors plus d'izhâr devant un hamza."},
        {"titre": "Au début de la lecture", "texte": "Si l'on commence la lecture par un mot comme اَ۬لَارْضِ, plusieurs façons d'attaquer sont admises ; votre enseignant vous montrera celle qu'il enseigne."}
      ],
      "exemples": [
        {"ref": "23:1", "mot": "قد افلح", "note": "Naql : la fatha du hamza passe au dâl."},
        {"ref": "113:1", "mot": "قل اعوذ", "note": "Naql : « qula ‘ûdhu »."},
        {"ref": "2:125", "mot": "من امن", "note": "Naql sur le nûn : « mana âmana »."},
        {"ref": "108:3", "mot": "الابتر", "note": "Naql sur le lâm de l'article."},
        {"ref": "2:3", "mot": "وبالاخره", "note": "Naql sur le lâm de l'article : « wa bil-âkhira »."}
      ],
      "questions": [
        {"q": "Comment Warsh lit-il قَدْ أَفْلَحَ ?", "choix": ["qad aflaha", "qada flaha", "qadâflaha"], "bonne": 1, "explication": "La voyelle du hamza passe au dâl, le hamza n'est plus prononcé."},
        {"q": "Le naql concerne-t-il une lettre de prolongation finale ?", "choix": ["Oui", "Non"], "bonne": 1, "explication": "Le naql concerne une lettre sâkina qui n'est pas une lettre de prolongation."},
        {"q": "Dans مَنَ اٰمَنَ, que devient le nûn ?", "choix": ["Il prend la fatha du hamza", "Il est assimilé", "Il devient mîm"], "bonne": 0, "explication": "Le nûn reçoit la voyelle du hamza : naql.", "ref": "2:125"},
        {"q": "Quel mot montre le naql sur l'article ?", "choix": ["اَ۬لَابْتَرُ", "اَ۬لصَّلَوٰةَ", "اَ۬لسَّمَآءِ"], "bonne": 0, "explication": "Dans اَ۬لَابْتَرُ, la voyelle du hamza passe au lâm de l'article."}
      ]
    },
    {
      "id": "taqlil",
      "niveau": "avance",
      "titre": "At-taqlîl et l'imâla",
      "titreAr": "التقليل والإمالة",
      "resume": "Incliner la fatha et l'alif vers la kasra.",
      "sections": [
        {"titre": "Définitions", "texte": "L'imâla kubrâ incline fortement la fatha vers la kasra (son proche de « è » ouvert). La taqlîl (ou imâla sughrâ) est intermédiaire entre la fatha et l'imâla kubrâ."},
        {"titre": "Mots terminés par râ’ + alif maqsûra", "texte": "Les mots où l'alif final (écrit ى) suit un râ’, comme اَلنَّصَٰر۪ىٰ, ذِكْر۪ىٰ, اَ۬لْكُبْر۪ىٰ, reçoivent la taqlîl chez Warsh."},
        {"titre": "Alif suivi d'un râ’ final à la kasra", "texte": "L'alif suivi d'un râ’ portant une kasra en fin de mot reçoit aussi la taqlîl : لِلْكٰ۪فِرِينَ, أَبْصٰ۪رِهِمْ, اِ۬لنَّه۪ارِ."},
        {"titre": "Autres alif maqsûra", "texte": "Pour les autres mots terminés par ى d'origine yâ’ (هُد۪ىٰ, مُوس۪ىٰ), Warsh lit avec fath ou taqlîl selon les voies ; le Mushaf de Médine en Warsh marque la taqlîl. Les fins de versets de certaines sourates suivent aussi la taqlîl."},
        {"titre": "L'imâla kubrâ", "texte": "Chez Warsh, l'imâla kubrâ ne se fait que dans le hâ’ de طه (début de la sourate 20)."}
      ],
      "exemples": [
        {"ref": "2:61", "mot": "والنصري", "note": "Taqlîl : râ’ suivi d'alif maqsûra."},
        {"ref": "6:69", "mot": "ذكري", "note": "Taqlîl dans ذِكْر۪ىٰ."},
        {"ref": "2:23", "mot": "للكفرين", "note": "Taqlîl de l'alif suivi d'un râ’ à la kasra."},
        {"ref": "2:15", "mot": "بالهدي", "note": "Alif maqsûra d'origine yâ’ : taqlîl marquée dans le Mushaf."},
        {"ref": "20:1", "mot": "طه", "note": "Imâla kubrâ du hâ’ : le seul cas chez Warsh."}
      ],
      "questions": [
        {"q": "Où Warsh fait-il l'imâla kubrâ ?", "choix": ["Dans toutes les fins de versets", "Seulement dans le hâ’ de طه", "Dans tous les alif maqsûra"], "bonne": 1, "explication": "Chez Warsh, l'imâla kubrâ est limitée au hâ’ de طه."},
        {"q": "Quelle règle pour وَالنَّصَٰر۪ىٰ ?", "choix": ["Fath", "Taqlîl", "Imâla kubrâ"], "bonne": 1, "explication": "Râ’ suivi d'alif maqsûra : taqlîl.", "ref": "2:61"},
        {"q": "La taqlîl est…", "choix": ["une fatha pure", "entre la fatha et l'imâla kubrâ", "une kasra pure"], "bonne": 1, "explication": "La taqlîl est intermédiaire."},
        {"q": "Dans لِلْكٰ۪فِرِينَ, pourquoi l'alif reçoit-il la taqlîl ?", "choix": ["Il est suivi d'un râ’ à la kasra", "Il est en début de mot", "Il précède un hamza"], "bonne": 0, "explication": "Alif suivi d'un râ’ portant la kasra : taqlîl."}
      ]
    },
    {
      "id": "ra",
      "niveau": "avance",
      "titre": "Le râ’ : tafkhîm et tarqîq",
      "titreAr": "ترقيق الراءات وتفخيمها",
      "resume": "Quand le râ’ est-il épais, quand est-il fin chez Warsh ?",
      "sections": [
        {"titre": "Principe", "texte": "Le râ’ est épais (tafkhîm) quand il porte une fatha ou une damma, et fin (tarqîq) quand il porte une kasra. Warsh a cependant un cas particulier important."},
        {"titre": "Le tarqîq propre à Warsh", "texte": "Chez Warsh, un râ’ portant fatha ou damma devient fin s'il est précédé, dans le même mot, d'une kasra d'origine ou d'un yâ’ sâkin : خَيْرٞ, قَدِيرٞ, بَصِيراٗ, خَبِيراٗ."},
        {"titre": "Les exceptions", "texte": "Le râ’ reste épais s'il est suivi d'une lettre d'élévation (comme le tâ’ dans صِرَٰطَ), dans les noms non arabes comme إِبْرَٰهِيمَ, إِسْرَآءِيلَ et عِمْرَٰنَ, et dans d'autres cas que l'enseignant précisera."},
        {"titre": "Le râ’ à la kasra", "texte": "Le râ’ portant une kasra est toujours fin, chez tous les lecteurs : اَ۬لْخَيْرِ."}
      ],
      "exemples": [
        {"ref": "4:127", "mot": "خير", "note": "Tarqîq chez Warsh : yâ’ sâkin avant le râ’."},
        {"ref": "4:133", "mot": "بصيرا", "note": "Tarqîq : yâ’ sâkin avant le râ’."},
        {"ref": "2:147", "mot": "قدير", "note": "Tarqîq : yâ’ sâkin avant le râ’."},
        {"ref": "1:6", "mot": "صرط", "note": "Tafkhîm : le râ’ est suivi du tâ’, lettre d'élévation."},
        {"ref": "2:124", "mot": "ابرهيم", "note": "Tafkhîm : nom non arabe."}
      ],
      "questions": [
        {"q": "Chez Warsh, comment se prononce le râ’ de خَيْرٞ ?", "choix": ["Épais", "Fin"], "bonne": 1, "explication": "Le râ’ est précédé d'un yâ’ sâkin : tarqîq chez Warsh."},
        {"q": "Pourquoi le râ’ de صِرَٰطَ reste-t-il épais ?", "choix": ["Il porte une kasra", "Il est suivi d'une lettre d'élévation", "Il est en fin de mot"], "bonne": 1, "explication": "Le tâ’ qui suit est une lettre d'élévation : tafkhîm."},
        {"q": "Le râ’ de إِبْرَٰهِيمَ est…", "choix": ["fin, à cause de la kasra", "épais, nom non arabe"], "bonne": 1, "explication": "Les noms non arabes gardent le tafkhîm."},
        {"q": "Un râ’ portant une kasra est…", "choix": ["toujours fin", "toujours épais"], "bonne": 0, "explication": "Le râ’ à la kasra est fin pour tous les lecteurs."}
      ]
    },
    {
      "id": "lam",
      "niveau": "avance",
      "titre": "Le lâm : taghlîz et tarqîq",
      "titreAr": "تغليظ اللامات",
      "resume": "L'épaississement du lâm après ص, ط et ظ chez Warsh.",
      "sections": [
        {"titre": "La règle de Warsh", "texte": "Le lâm est normalement fin. Chez Warsh, le lâm portant une fatha est épaissi (taghlîz) quand il est précédé de ص, ط ou ظ portant une fatha ou un sukûn : اَ۬لصَّلَوٰةَ, ظَلَمُواْ, مَطْلَعِ, طَلَّقْتُمُ."},
        {"titre": "Le nom d'Allah", "texte": "Pour tous les lecteurs, le lâm du nom اللَّه est épais après une fatha ou une damma (قُلْ هُوَ اَ۬للَّهُ) et fin après une kasra (بِاللَّهِ)."},
        {"titre": "Cas particuliers", "texte": "Quand un alif sépare la lettre épaisse et le lâm, ou à la fin d'un verset dont la sourate suit la taqlîl, plusieurs lectures sont rapportées ; suivez celle de votre enseignant."}
      ],
      "exemples": [
        {"ref": "2:2", "mot": "الصلوه", "note": "Taghlîz : lâm à la fatha après ص."},
        {"ref": "2:58", "mot": "ظلموا", "note": "Taghlîz : lâm à la fatha après ظ."},
        {"ref": "97:5", "mot": "مطلع", "note": "Taghlîz : lâm à la fatha après ط sâkin."},
        {"ref": "2:229", "mot": "طلقتم", "note": "Taghlîz : lâm à la fatha après ط."},
        {"ref": "112:1", "mot": "هو الله", "note": "Nom d'Allah après une damma : lâm épais."}
      ],
      "questions": [
        {"q": "Après quelles lettres Warsh épaissit-il le lâm à la fatha ?", "choix": ["ص ط ظ", "ق غ خ", "ب ت ث"], "bonne": 0, "explication": "Après ص, ط et ظ portant fatha ou sukûn."},
        {"q": "Le lâm de اَ۬لصَّلَوٰةَ chez Warsh est…", "choix": ["fin", "épais"], "bonne": 1, "explication": "Lâm à la fatha après ص à la fatha : taghlîz."},
        {"q": "Le lâm du nom d'Allah après une kasra (بِاللَّهِ) est…", "choix": ["épais", "fin"], "bonne": 1, "explication": "Après une kasra, le lâm du nom d'Allah est fin."},
        {"q": "Dans مَطْلَعِ, la lettre avant le lâm porte…", "choix": ["un sukûn", "une kasra"], "bonne": 0, "explication": "Le ط sâkin entraîne le taghlîz du lâm à la fatha.", "ref": "97:5"}
      ]
    },
    {
      "id": "waqf",
      "niveau": "avance",
      "titre": "Al-waqf et al-ibtidâ’ (l'arrêt et la reprise)",
      "titreAr": "الوقف والابتداء",
      "resume": "Où s'arrêter, comment s'arrêter, où reprendre.",
      "sections": [
        {"titre": "Les types d'arrêt", "texte": "Arrêt complet (tâmm) : le sens est achevé et sans lien avec la suite. Suffisant (kâfî) : le sens est achevé mais lié par le sens à la suite. Bon (hasan) : le sens est correct mais la suite y est liée grammaticalement ; on reprend alors un peu avant. Mauvais (qabîh) : le sens est incomplet ou faussé ; on l'évite."},
        {"titre": "Les signes du Mushaf", "texte": "Dans ce Mushaf, le signe ۖ indique un endroit où l'arrêt est conseillé. Sans signe, on peut s'arrêter en fin de verset ou par manque de souffle, en reprenant ensuite à un endroit qui garde le sens."},
        {"titre": "Comment s'arrêter", "texte": "On s'arrête sur un sukûn. Le tanwîn avec fatha devient un alif (بَصِيراٗ se termine par « basîrâ »). Le tâ’ marbûta se prononce hâ’. Une lettre de prolongation précédant la dernière lettre donne un madd ‘âridh (2, 4 ou 6 temps)."},
        {"titre": "La reprise (ibtidâ’)", "texte": "On reprend toujours à un endroit qui donne un sens correct. Pour commencer par un hamza de liaison, on le prononce avec la voyelle indiquée par le Mushaf."}
      ],
      "exemples": [
        {"ref": "4:133", "mot": "سميعا بصيرا", "note": "À l'arrêt sur بَصِيراٗ, le tanwîn devient un alif : « basîrâ »."},
        {"ref": "1:4", "mot": "نستعين", "note": "Signe ۖ en fin de verset ; à l'arrêt, madd ‘âridh."},
        {"ref": "2:229", "mot": "فقد ظلم", "note": "Exemple de reprise : on ne recommence pas au milieu d'une construction ; on reprend un peu avant."}
      ],
      "questions": [
        {"q": "Comment s'arrête-t-on sur un mot terminé par un tanwîn avec fatha ?", "choix": ["On garde le tanwîn", "On prononce un alif", "On prononce un nûn"], "bonne": 1, "explication": "Le tanwîn avec fatha devient un alif à l'arrêt."},
        {"q": "Que fait-on après un arrêt « hasan » lié grammaticalement à la suite ?", "choix": ["On reprend au mot suivant", "On reprend un peu avant", "On saute le verset"], "bonne": 1, "explication": "On reprend un peu avant pour garder le sens."},
        {"q": "L'arrêt qui fausse le sens s'appelle…", "choix": ["tâmm", "kâfî", "qabîh"], "bonne": 2, "explication": "L'arrêt qabîh (mauvais) est à éviter."},
        {"q": "À l'arrêt, le tâ’ marbûta se prononce…", "choix": ["tâ’", "hâ’"], "bonne": 1, "explication": "Le tâ’ marbûta devient hâ’ à l'arrêt."}
      ]
    },
    {
      "id": "particularites",
      "niveau": "avance",
      "titre": "Autres particularités de Warsh",
      "titreAr": "من فرش الحروف",
      "resume": "Idghâm du dâl de qad, yâ’ de la première personne, yâ’ ajoutés en liaison.",
      "sections": [
        {"titre": "Le dâl de قَدْ devant ظ et ض", "texte": "Chez Warsh, le dâl de قَدْ s'assimile au ظ et au ض qui le suivent : فَقَد ظَّلَمَ se lit « faqazh-zhalama » (avec un ظ doublé)."},
        {"titre": "Le yâ’ de la première personne (yâ’ al-idhâfa)", "texte": "Nâfi‘ lit souvent ce yâ’ avec une fatha, notamment devant un hamza : إِنِّيَ أَعْلَمُ (« inniya a‘lamu »)."},
        {"titre": "Les yâ’ ajoutés en liaison (yâ’ az-zawâ’id)", "texte": "Certains mots se terminent par une kasra dans l'écriture, mais Warsh prononce un yâ’ de prolongation en liaison seulement : اُ۬لدَّاعِۦٓ إِلَىٰ se lit « ad-dâ‘î ilâ ». Le Mushaf l'indique par un petit yâ’. À l'arrêt, ce yâ’ ne se prononce pas."}
      ],
      "exemples": [
        {"ref": "2:229", "mot": "فقد ظلم", "note": "Idghâm du dâl dans le ظ."},
        {"ref": "12:96", "mot": "اني اعلم", "note": "Yâ’ al-idhâfa avec fatha devant un hamza."},
        {"ref": "54:6", "mot": "الداع الي", "note": "Yâ’ ajouté en liaison, indiqué par le petit yâ’."}
      ],
      "questions": [
        {"q": "Comment Warsh lit-il فَقَدْ ظَلَمَ ?", "choix": ["Dâl prononcé clairement", "Dâl assimilé au ظ"], "bonne": 1, "explication": "Warsh assimile le dâl de qad au ظ."},
        {"q": "Dans إِنِّيَ أَعْلَمُ, le yâ’ porte…", "choix": ["une fatha", "un sukûn"], "bonne": 0, "explication": "Nâfi‘ lit ce yâ’ de la première personne avec une fatha.", "ref": "12:96"},
        {"q": "À l'arrêt sur اُ۬لدَّاعِ, prononce-t-on le yâ’ ajouté ?", "choix": ["Oui", "Non"], "bonne": 1, "explication": "Le yâ’ ajouté ne se prononce qu'en liaison."}
      ]
    }
  ]
};
