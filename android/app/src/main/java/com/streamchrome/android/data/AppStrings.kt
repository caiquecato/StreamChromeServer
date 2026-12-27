package com.streamchrome.android.data

import java.util.Locale

data class LocalizedStrings(
    val appName: String,
    val movies: String,
    val series: String,
    val popular: String,
    val topImdb: String,
    val allGenres: String,
    val searchPlaceholder: String,
    val searchAction: String,
    val clearSearch: String,
    val continueWatching: String,
    val retry: String,
    val emptyCatalog: String,
    val catalogLoadError: String,
    val setupAddonBannerTitle: String,
    val setupAddonBannerBody: String,
    val configure: String,
    val back: String,
    val settings: String,
    val castLabel: String,
    val directorLabel: String,
    val seasonsAndEpisodes: String,
    val specials: String,
    val seasonShort: (Int) -> String,
    val inProgress: String,
    val sources: String,
    val episodeSources: (Int, Int) -> String,
    val refresh: String,
    val loadingSources: String,
    val configureAddonsButton: String,
    val noAddonsConfiguredError: String,
    val noSourcesFoundError: String,
    val streamsFetchError: String,
    val titleUnavailable: String,
    val backToCatalog: String,
    val instant: String,
    val requiresDebridHttp: String,
    val castToTv: String,
    val play: String,
    val unavailable: String,
    val audio: String,
    val subtitles: String,
    val audioTrackDialogTitle: String,
    val subtitlesDialogTitle: String,
    val disableSubtitles: String,
    val noTracksFound: String,
    val unknownTrack: String,
    val trackNumber: (Int) -> String,
    val close: String,
    val backToSources: String,
    val noStreamSelected: String,
    val playbackErrorFallback: String,
    val castToTitle: String,
    val castToSubtitle: String,
    val castingOn: (String) -> String,
    val pause: String,
    val resume: String,
    val stop: String,
    val castEnded: String,
    val chromecastSection: String,
    val dlnaSection: String,
    val noTvFoundHint: String,
    val externalAppsSection: String,
    val wvcTitle: String,
    val wvcSubtitle: String,
    val openExternalAppTitle: String,
    val openExternalAppSubtitle: String,
    val wvcOpenError: String,
    val noExternalAppError: String,
    val rescan: String,
    val scanning: String,
    val connectingTo: (String) -> String,
    val playingOn: (String) -> String,
    val castConnectFailed: String,
    val sendingTo: (String) -> String,
    val dlnaRefused: String,
    val appearanceSection: String,
    val styleLabel: String,
    val themeLabel: String,
    val themeSystem: String,
    val themeDark: String,
    val themeLight: String,
    val posterDensityLabel: String,
    val densityCompact: String,
    val densityStandard: String,
    val densityComfortable: String,
    val languageSection: String,
    val appLanguageLabel: String,
    val translateSynopsesTitle: String,
    val translateSynopsesDescActive: (String) -> String,
    val translateSynopsesDescEnglish: String,
    val addonsSection: String,
    val addonsHint: String,
    val manifestPlaceholder: String,
    val addAddon: String,
    val validating: String,
    val configuredAddonsCount: (Int) -> String,
    val noAddonsYet: String,
    val remove: String,
    val playbackSection: String,
    val autoResumeTitle: String,
    val autoResumeDesc: String,
    val skipIntervalLabel: String,
    val clearHistoryButton: String,
    val updatesSection: String,
    val currentVersionLabel: (String) -> String,
    val checkForUpdates: String,
    val checkingUpdates: String,
    val updateAvailable: (String) -> String,
    val upToDate: String,
    val downloadAndInstall: String,
    val downloadingUpdate: (Int) -> String,
    val installPermissionHint: String,
    val updateFailed: String,
    val aboutSection: String,
    val pasteManifestError: String,
    val addonAddedMessage: (String) -> String,
    val addonValidateError: String,
    val addonRemovedMessage: String,
    val historyClearedMessage: String,
    val allSources: (Int) -> String,
    val allLanguages: String,
    val filterByLanguage: String,
    val noSourcesMatchFilter: String,
    val clearFilters: String,
    val ptBrLabel: String,
    val portugueseBrInline: String,
    val nextEpisode: String,
    val loadingNextEpisode: String,
    val connectedToTv: (String) -> String,
    val disconnectTv: String,
    val tvAudioTracks: String,
    val tvSubtitleTracks: String,
    val dlnaNoTrackSwitchHint: String,
    val favorites: String,
    val addToFavorites: String,
    val removeFromFavorites: String,
    val switchDevice: String,
    val castEmbeddedAudioLimitHint: String,
    val sendFromPhoneQr: String,
    val qrDialogTitle: String,
    val qrDialogHint: String,
    val qrWaiting: String,
    val qrReceived: String,
    val qrNoWifi: String,
    val watched: String,
    val markWatched: String,
    val markUnwatched: String,
)

object AppStrings {

    private val en = LocalizedStrings(
        appName = "StreamChrome",
        movies = "Movies",
        series = "Series",
        popular = "Popular",
        topImdb = "Top IMDb",
        allGenres = "All",
        searchPlaceholder = "Search title or IMDb ID...",
        searchAction = "Search",
        clearSearch = "Clear search",
        continueWatching = "Continue Watching",
        retry = "Try again",
        emptyCatalog = "No titles found.",
        catalogLoadError = "Could not load catalog.",
        setupAddonBannerTitle = "Add a Stremio Addon",
        setupAddonBannerBody = "Connect a Stremio addon manifest to load streams and subtitles.",
        configure = "Add",
        back = "Back",
        settings = "Settings",
        castLabel = "Cast",
        directorLabel = "Director",
        seasonsAndEpisodes = "Seasons & Episodes",
        specials = "Specials",
        seasonShort = { s -> "S$s" },
        inProgress = "Watching",
        sources = "Available Sources",
        episodeSources = { s, e -> "Sources · S%02dE%02d".format(s, e) },
        refresh = "Refresh",
        loadingSources = "Loading addon sources...",
        configureAddonsButton = "Configure Stremio Addons",
        noAddonsConfiguredError = "No Stremio addon configured yet. Add one in Settings.",
        noSourcesFoundError = "No playable sources found from your configured addons.",
        streamsFetchError = "Could not query configured Stremio addons.",
        titleUnavailable = "Title unavailable.",
        backToCatalog = "Back to catalog",
        instant = "Instant",
        requiresDebridHttp = "Requires Debrid / HTTP",
        castToTv = "Cast to TV",
        play = "Play",
        unavailable = "Unavailable",
        audio = "Audio",
        subtitles = "Subtitles",
        audioTrackDialogTitle = "Audio Track",
        subtitlesDialogTitle = "Subtitles",
        disableSubtitles = "Disable subtitles",
        noTracksFound = "No tracks found in this stream.",
        unknownTrack = "Unknown",
        trackNumber = { n -> "Track $n" },
        close = "Close",
        backToSources = "Back to sources",
        noStreamSelected = "No stream selected. Go back",
        playbackErrorFallback = "Could not play this stream.",
        castToTitle = "Cast to",
        castToSubtitle = "Chromecast, Smart TV (DLNA) or external app",
        castingOn = { dev -> "Casting on $dev" },
        pause = "Pause",
        resume = "Resume",
        stop = "Stop",
        castEnded = "Casting stopped.",
        chromecastSection = "Chromecast / Google TV",
        dlnaSection = "Smart TV / DLNA on Wi-Fi",
        noTvFoundHint = "No Chromecast or DLNA TV found yet. Ensure both devices share the same Wi-Fi, or use an external app below.",
        externalAppsSection = "External apps (AirPlay / Roku / WebOS / VLC)",
        wvcTitle = "Web Video Caster",
        wvcSubtitle = "Send direct stream and subtitle to Web Video Caster",
        openExternalAppTitle = "Open with another app (VLC / Player)",
        openExternalAppSubtitle = "Open Android app chooser to cast or play externally",
        wvcOpenError = "Could not open Web Video Caster.",
        noExternalAppError = "No compatible external player found.",
        rescan = "Rescan",
        scanning = "Scanning...",
        connectingTo = { name -> "Connecting to $name..." },
        playingOn = { name -> "Playing on $name." },
        castConnectFailed = "Failed to connect to Chromecast.",
        sendingTo = { name -> "Sending to $name..." },
        dlnaRefused = "DLNA TV rejected the stream.",
        appearanceSection = "Appearance",
        styleLabel = "Visual style",
        themeLabel = "Theme",
        themeSystem = "System",
        themeDark = "Dark",
        themeLight = "Light",
        posterDensityLabel = "Poster grid",
        densityCompact = "Compact",
        densityStandard = "Standard",
        densityComfortable = "Large",
        languageSection = "Language & Metadata",
        appLanguageLabel = "App language",
        translateSynopsesTitle = "Translate synopses",
        translateSynopsesDescActive = { lang -> "Translates English synopses to $lang while keeping original titles." },
        translateSynopsesDescEnglish = "Synopses are already displayed in English.",
        addonsSection = "Stremio Addons",
        addonsHint = "Paste an HTTPS (or stremio://) URL ending in /manifest.json. Stored only on this device.",
        manifestPlaceholder = "https://.../manifest.json",
        addAddon = "Validate & Add",
        validating = "Validating...",
        configuredAddonsCount = { n -> "Configured addons ($n)" },
        noAddonsYet = "No Stremio addons added yet.",
        remove = "Remove",
        playbackSection = "Playback",
        autoResumeTitle = "Auto-resume playback",
        autoResumeDesc = "Continues from where you paused (between 15s and 95%).",
        skipIntervalLabel = "Seek interval",
        clearHistoryButton = "Clear Continue Watching history",
        updatesSection = "Updates",
        currentVersionLabel = { v -> "Installed version: v$v" },
        checkForUpdates = "Check for updates",
        checkingUpdates = "Checking...",
        updateAvailable = { v -> "Version v$v is available to install." },
        upToDate = "You are on the latest version.",
        downloadAndInstall = "Download & Install",
        downloadingUpdate = { p -> "Downloading update ($p%)..." },
        installPermissionHint = "Allow installing apps from this source, then tap Download & Install again.",
        updateFailed = "Could not check or download the update.",
        aboutSection = "About",
        pasteManifestError = "Paste a valid /manifest.json URL.",
        addonAddedMessage = { name -> "Addon \"$name\" added." },
        addonValidateError = "Could not validate the Stremio addon.",
        addonRemovedMessage = "Addon removed.",
        historyClearedMessage = "Continue Watching history cleared.",
        allSources = { n -> "All sources ($n)" },
        allLanguages = "All languages",
        filterByLanguage = "Audio language",
        noSourcesMatchFilter = "No sources match the selected filter.",
        clearFilters = "Clear filters",
        ptBrLabel = "Portuguese (BR)",
        portugueseBrInline = "Portuguese (BR)",
        nextEpisode = "Next ep.",
        loadingNextEpisode = "Loading next episode...",
        connectedToTv = { dev -> "Connected to $dev" },
        disconnectTv = "Disconnect",
        tvAudioTracks = "TV audio",
        tvSubtitleTracks = "TV subtitles",
        dlnaNoTrackSwitchHint = "DLNA does not support remote audio/subtitle track switching. Use Chromecast or Web Video Caster for multi-audio control.",
        favorites = "Favorites",
        addToFavorites = "Add to favorites",
        removeFromFavorites = "Remove from favorites",
        switchDevice = "Switch TV",
        castEmbeddedAudioLimitHint = "Chromecast's default receiver does not expose embedded MKV audio tracks. For multi-audio MKV files, use Web Video Caster below or pick a different audio source before casting.",
        sendFromPhoneQr = "Send from phone (QR Code)",
        qrDialogTitle = "Add addon via phone",
        qrDialogHint = "Scan this QR code with your phone on the same Wi-Fi, paste the manifest.json URL, and tap Send.",
        qrWaiting = "Waiting for link from phone…",
        qrReceived = "Link received! Adding addon…",
        qrNoWifi = "Connect to Wi-Fi to receive an addon link from another device.",
        watched = "Watched",
        markWatched = "Mark watched",
        markUnwatched = "Unmark watched",
    )

    private val pt = LocalizedStrings(
        appName = "StreamChrome",
        movies = "Filmes",
        series = "Séries",
        popular = "Populares",
        topImdb = "Top IMDb",
        allGenres = "Todos",
        searchPlaceholder = "Buscar título ou ID IMDb...",
        searchAction = "Buscar",
        clearSearch = "Limpar busca",
        continueWatching = "Continuar Assistindo",
        retry = "Tentar novamente",
        emptyCatalog = "Nenhum título encontrado.",
        catalogLoadError = "Não foi possível carregar o catálogo.",
        setupAddonBannerTitle = "Adicione um Stremio Addon",
        setupAddonBannerBody = "Conecte um manifest do Stremio para carregar fontes e legendas.",
        configure = "Adicionar",
        back = "Voltar",
        settings = "Configurações",
        castLabel = "Elenco",
        directorLabel = "Direção",
        seasonsAndEpisodes = "Temporadas e Episódios",
        specials = "Especiais",
        seasonShort = { s -> "Temp $s" },
        inProgress = "Assistindo",
        sources = "Fontes disponíveis",
        episodeSources = { s, e -> "Fontes · T%02dE%02d".format(s, e) },
        refresh = "Atualizar",
        loadingSources = "Buscando fontes dos addons...",
        configureAddonsButton = "Configurar Stremio Addons",
        noAddonsConfiguredError = "Nenhum Stremio addon configurado ainda. Adicione nas Configurações.",
        noSourcesFoundError = "Nenhuma fonte reproduzível encontrada nos seus addons.",
        streamsFetchError = "Falha ao consultar os addons do Stremio.",
        titleUnavailable = "Título indisponível.",
        backToCatalog = "Voltar ao catálogo",
        instant = "Instantâneo",
        requiresDebridHttp = "Requer Debrid / HTTP",
        castToTv = "Transmitir para TV",
        play = "Reproduzir",
        unavailable = "Indisponível",
        audio = "Áudio",
        subtitles = "Legendas",
        audioTrackDialogTitle = "Faixa de Áudio",
        subtitlesDialogTitle = "Legendas",
        disableSubtitles = "Desativar legendas",
        noTracksFound = "Nenhuma faixa encontrada neste stream.",
        unknownTrack = "Desconhecido",
        trackNumber = { n -> "Faixa $n" },
        close = "Fechar",
        backToSources = "Voltar às fontes",
        noStreamSelected = "Stream não selecionado. Voltar",
        playbackErrorFallback = "Não foi possível reproduzir este stream.",
        castToTitle = "Transmitir para",
        castToSubtitle = "Chromecast, Smart TV (DLNA) ou app externo",
        castingOn = { dev -> "Transmitindo em $dev" },
        pause = "Pausar",
        resume = "Retomar",
        stop = "Parar",
        castEnded = "Transmissão encerrada.",
        chromecastSection = "Chromecast / Google TV",
        dlnaSection = "Smart TV / DLNA no Wi-Fi",
        noTvFoundHint = "Nenhuma TV Chromecast ou DLNA encontrada ainda. Confira se TV e celular estão no mesmo Wi-Fi ou use um app externo abaixo.",
        externalAppsSection = "Apps externos (AirPlay / Roku / WebOS / VLC)",
        wvcTitle = "Web Video Caster",
        wvcSubtitle = "Envia link direto e legenda para o Web Video Caster",
        openExternalAppTitle = "Abrir em outro app (VLC / Player)",
        openExternalAppSubtitle = "Abre o seletor do Android para transmitir ou reproduzir",
        wvcOpenError = "Não foi possível abrir o Web Video Caster.",
        noExternalAppError = "Nenhum app externo compatível encontrado.",
        rescan = "Reescanear",
        scanning = "Procurando...",
        connectingTo = { name -> "Conectando a $name..." },
        playingOn = { name -> "Reproduzindo em $name." },
        castConnectFailed = "Falha ao conectar ao Chromecast.",
        sendingTo = { name -> "Enviando para $name..." },
        dlnaRefused = "TV DLNA recusou o stream.",
        appearanceSection = "Aparência",
        styleLabel = "Estilo visual",
        themeLabel = "Tema",
        themeSystem = "Sistema",
        themeDark = "Escuro",
        themeLight = "Claro",
        posterDensityLabel = "Tamanho dos cartazes",
        densityCompact = "Compacto",
        densityStandard = "Padrão",
        densityComfortable = "Grande",
        languageSection = "Idioma e Metadados",
        appLanguageLabel = "Idioma do aplicativo",
        translateSynopsesTitle = "Traduzir sinopses",
        translateSynopsesDescActive = { lang -> "Traduz sinopses para $lang mantendo títulos originais." },
        translateSynopsesDescEnglish = "Sinopses já exibidas no idioma original.",
        addonsSection = "Stremio Addons",
        addonsHint = "Cole a URL HTTPS (ou stremio://) terminando em /manifest.json. Salvo apenas neste aparelho.",
        manifestPlaceholder = "https://.../manifest.json",
        addAddon = "Validar e Adicionar",
        validating = "Validando...",
        configuredAddonsCount = { n -> "Addons configurados ($n)" },
        noAddonsYet = "Nenhum addon configurado ainda.",
        remove = "Remover",
        playbackSection = "Reprodução",
        autoResumeTitle = "Retomar reprodução automaticamente",
        autoResumeDesc = "Continua de onde você parou (entre 15s e 95%).",
        skipIntervalLabel = "Avanço / retrocesso",
        clearHistoryButton = "Limpar histórico de Continuar Assistindo",
        updatesSection = "Atualizações",
        currentVersionLabel = { v -> "Versão instalada: v$v" },
        checkForUpdates = "Verificar atualizações",
        checkingUpdates = "Verificando...",
        updateAvailable = { v -> "Versão v$v disponível para instalar." },
        upToDate = "Você já está na versão mais recente.",
        downloadAndInstall = "Baixar e instalar",
        downloadingUpdate = { p -> "Baixando atualização ($p%)..." },
        installPermissionHint = "Permita instalar apps desta fonte nas configurações e toque em Baixar e instalar novamente.",
        updateFailed = "Não foi possível verificar ou baixar a atualização.",
        aboutSection = "Sobre",
        pasteManifestError = "Cole uma URL /manifest.json válida.",
        addonAddedMessage = { name -> "Addon \"$name\" adicionado." },
        addonValidateError = "Não foi possível validar o addon.",
        addonRemovedMessage = "Addon removido.",
        historyClearedMessage = "Histórico de Continuar Assistindo limpo.",
        allSources = { n -> "Todas fontes ($n)" },
        allLanguages = "Todos idiomas",
        filterByLanguage = "Idioma do áudio",
        noSourcesMatchFilter = "Nenhuma fonte corresponde ao filtro.",
        clearFilters = "Limpar filtros",
        ptBrLabel = "Português (BR)",
        portugueseBrInline = "Português (BR)",
        nextEpisode = "Próx. ep.",
        loadingNextEpisode = "Carregando próximo episódio...",
        connectedToTv = { dev -> "Conectado em $dev" },
        disconnectTv = "Desconectar",
        tvAudioTracks = "Áudio na TV",
        tvSubtitleTracks = "Legendas na TV",
        dlnaNoTrackSwitchHint = "DLNA não permite trocar áudio/legenda remotamente. Use Chromecast ou Web Video Caster para escolher as faixas.",
        favorites = "Favoritos",
        addToFavorites = "Adicionar aos favoritos",
        removeFromFavorites = "Remover dos favoritos",
        switchDevice = "Trocar TV",
        castEmbeddedAudioLimitHint = "O receptor padrão do Chromecast não expõe faixas de áudio embutidas em MKV. Para MKV com vários áudios, use o Web Video Caster abaixo ou escolha outra fonte dublada antes de transmitir.",
        sendFromPhoneQr = "Enviar pelo celular (QR Code)",
        qrDialogTitle = "Adicionar addon pelo celular",
        qrDialogHint = "Aponte a câmera do celular (no mesmo Wi-Fi) para este QR Code, cole o link manifest.json e toque em Enviar.",
        qrWaiting = "Aguardando link do celular…",
        qrReceived = "Link recebido! Salvando addon…",
        qrNoWifi = "Conecte-se ao Wi-Fi para receber o link do addon pelo celular.",
        watched = "Visto",
        markWatched = "Marcar visto",
        markUnwatched = "Desmarcar visto",
    )

    private val es = LocalizedStrings(
        appName = "StreamChrome",
        movies = "Películas",
        series = "Series",
        popular = "Populares",
        topImdb = "Top IMDb",
        allGenres = "Todos",
        searchPlaceholder = "Buscar título o ID IMDb...",
        searchAction = "Buscar",
        clearSearch = "Limpiar búsqueda",
        continueWatching = "Seguir viendo",
        retry = "Intentar de nuevo",
        emptyCatalog = "No se encontraron títulos.",
        catalogLoadError = "No se pudo cargar el catálogo.",
        setupAddonBannerTitle = "Agrega un Stremio Addon",
        setupAddonBannerBody = "Conecta un manifest de Stremio para cargar fuentes y subtítulos.",
        configure = "Agregar",
        back = "Volver",
        settings = "Configuración",
        castLabel = "Reparto",
        directorLabel = "Dirección",
        seasonsAndEpisodes = "Temporadas y Episodios",
        specials = "Especiales",
        seasonShort = { s -> "T$s" },
        inProgress = "Viendo",
        sources = "Fuentes disponibles",
        episodeSources = { s, e -> "Fuentes · T%02dE%02d".format(s, e) },
        refresh = "Actualizar",
        loadingSources = "Buscando fuentes de los addons...",
        configureAddonsButton = "Configurar Stremio Addons",
        noAddonsConfiguredError = "Ningún addon de Stremio configurado aún. Agrégalo en Configuración.",
        noSourcesFoundError = "No se encontraron fuentes reproducibles en tus addons.",
        streamsFetchError = "No se pudieron consultar los addons de Stremio.",
        titleUnavailable = "Título no disponible.",
        backToCatalog = "Volver al catálogo",
        instant = "Instantáneo",
        requiresDebridHttp = "Requiere Debrid / HTTP",
        castToTv = "Transmitir a TV",
        play = "Reproducir",
        unavailable = "No disponible",
        audio = "Audio",
        subtitles = "Subtítulos",
        audioTrackDialogTitle = "Pista de Audio",
        subtitlesDialogTitle = "Subtítulos",
        disableSubtitles = "Desactivar subtítulos",
        noTracksFound = "No se encontraron pistas en este stream.",
        unknownTrack = "Desconocido",
        trackNumber = { n -> "Pista $n" },
        close = "Cerrar",
        backToSources = "Volver a fuentes",
        noStreamSelected = "No hay stream seleccionado. Volver",
        playbackErrorFallback = "No se pudo reproducir este stream.",
        castToTitle = "Transmitir a",
        castToSubtitle = "Chromecast, Smart TV (DLNA) o app externa",
        castingOn = { dev -> "Transmitiendo en $dev" },
        pause = "Pausar",
        resume = "Reanudar",
        stop = "Detener",
        castEnded = "Transmisión detenida.",
        chromecastSection = "Chromecast / Google TV",
        dlnaSection = "Smart TV / DLNA en Wi-Fi",
        noTvFoundHint = "No se encontró ninguna TV Chromecast o DLNA aún. Verifica el Wi-Fi o usa una app externa abajo.",
        externalAppsSection = "Apps externas (AirPlay / Roku / WebOS / VLC)",
        wvcTitle = "Web Video Caster",
        wvcSubtitle = "Envía el enlace directo y subtítulo a Web Video Caster",
        openExternalAppTitle = "Abrir en otra app (VLC / Reproductor)",
        openExternalAppSubtitle = "Abre el selector de Android para transmitir o reproducir",
        wvcOpenError = "No se pudo abrir Web Video Caster.",
        noExternalAppError = "No se encontró ninguna app compatible.",
        rescan = "Reescanear",
        scanning = "Buscando...",
        connectingTo = { name -> "Conectando a $name..." },
        playingOn = { name -> "Reproduciendo en $name." },
        castConnectFailed = "Error al conectar con Chromecast.",
        sendingTo = { name -> "Enviando a $name..." },
        dlnaRefused = "La TV DLNA rechazó el stream.",
        appearanceSection = "Apariencia",
        styleLabel = "Estilo visual",
        themeLabel = "Tema",
        themeSystem = "Sistema",
        themeDark = "Oscuro",
        themeLight = "Claro",
        posterDensityLabel = "Tamaño de pósters",
        densityCompact = "Compacto",
        densityStandard = "Estándar",
        densityComfortable = "Grande",
        languageSection = "Idioma y Metadatos",
        appLanguageLabel = "Idioma de la app",
        translateSynopsesTitle = "Traducir sinopsis",
        translateSynopsesDescActive = { lang -> "Traduce sinopsis a $lang manteniendo títulos originales." },
        translateSynopsesDescEnglish = "Las sinopsis ya se muestran en inglés.",
        addonsSection = "Stremio Addons",
        addonsHint = "Pega una URL HTTPS (o stremio://) terminada en /manifest.json. Guardado solo en este dispositivo.",
        manifestPlaceholder = "https://.../manifest.json",
        addAddon = "Validar y Agregar",
        validating = "Validando...",
        configuredAddonsCount = { n -> "Addons configurados ($n)" },
        noAddonsYet = "Aún no hay addons configurados.",
        remove = "Quitar",
        playbackSection = "Reproducción",
        autoResumeTitle = "Reanudar automáticamente",
        autoResumeDesc = "Continúa donde lo dejaste (entre 15s y 95%).",
        skipIntervalLabel = "Salto rápido",
        clearHistoryButton = "Limpiar historial de Seguir viendo",
        updatesSection = "Actualizaciones",
        currentVersionLabel = { v -> "Versión instalada: v$v" },
        checkForUpdates = "Buscar actualizaciones",
        checkingUpdates = "Buscando...",
        updateAvailable = { v -> "Versión v$v disponible para instalar." },
        upToDate = "Ya tienes la última versión.",
        downloadAndInstall = "Descargar e instalar",
        downloadingUpdate = { p -> "Descargando actualización ($p%)..." },
        installPermissionHint = "Permite instalar apps de esta fuente y pulsa Descargar e instalar de nuevo.",
        updateFailed = "No se pudo comprobar o descargar la actualización.",
        aboutSection = "Acerca de",
        pasteManifestError = "Pega una URL /manifest.json válida.",
        addonAddedMessage = { name -> "Addon \"$name\" agregado." },
        addonValidateError = "No se pudo validar el addon.",
        addonRemovedMessage = "Addon eliminado.",
        historyClearedMessage = "Historial limpiado.",
        allSources = { n -> "Todas ($n)" },
        allLanguages = "Todos idiomas",
        filterByLanguage = "Idioma de audio",
        noSourcesMatchFilter = "Ninguna fuente coincide con el filtro.",
        clearFilters = "Limpiar filtros",
        ptBrLabel = "Portugués (BR)",
        portugueseBrInline = "Portugués (BR)",
        nextEpisode = "Sig. ep.",
        loadingNextEpisode = "Cargando siguiente episodio...",
        connectedToTv = { dev -> "Conectado a $dev" },
        disconnectTv = "Desconectar",
        tvAudioTracks = "Audio en TV",
        tvSubtitleTracks = "Subtítulos en TV",
        dlnaNoTrackSwitchHint = "DLNA no permite cambiar audio/subtítulos remotamente. Usa Chromecast o Web Video Caster.",
        favorites = "Favoritos",
        addToFavorites = "Agregar a favoritos",
        removeFromFavorites = "Quitar de favoritos",
        switchDevice = "Cambiar TV",
        castEmbeddedAudioLimitHint = "El receptor estándar de Chromecast no expone pistas de audio incrustadas en MKV. Para MKV multi-audio, usa Web Video Caster abajo o elige otra fuente antes de transmitir.",
        sendFromPhoneQr = "Enviar desde el celular (QR)",
        qrDialogTitle = "Agregar addon desde el celular",
        qrDialogHint = "Escanea este código QR con tu celular en el mismo Wi-Fi, pega el enlace manifest.json y pulsa Enviar.",
        qrWaiting = "Esperando enlace del celular…",
        qrReceived = "¡Enlace recibido! Guardando addon…",
        qrNoWifi = "Conéctate al Wi-Fi para recibir el enlace desde otro dispositivo.",
        watched = "Visto",
        markWatched = "Marcar visto",
        markUnwatched = "Desmarcar visto",
    )

    fun forLang(lang: AppLanguage): LocalizedStrings = when (lang) {
        AppLanguage.EN -> en
        AppLanguage.PT -> pt
        AppLanguage.ES -> es
    }

    fun genreLabel(raw: String, lang: AppLanguage): String {
        val key = raw.trim().lowercase(Locale.ROOT)
        return when (lang) {
            AppLanguage.EN -> raw
            AppLanguage.PT -> when (key) {
                "action" -> "Ação"
                "adventure" -> "Aventura"
                "animation" -> "Animação"
                "biography" -> "Biografia"
                "comedy" -> "Comédia"
                "crime" -> "Crime"
                "documentary" -> "Documentário"
                "drama" -> "Drama"
                "family" -> "Família"
                "fantasy" -> "Fantasia"
                "history" -> "História"
                "horror" -> "Terror"
                "music" -> "Música"
                "mystery" -> "Mistério"
                "romance" -> "Romance"
                "sci-fi" -> "Ficção Científica"
                "sport" -> "Esporte"
                "thriller" -> "Suspense"
                "war" -> "Guerra"
                "western" -> "Faroeste"
                else -> raw
            }
            AppLanguage.ES -> when (key) {
                "action" -> "Acción"
                "adventure" -> "Aventura"
                "animation" -> "Animación"
                "biography" -> "Biografía"
                "comedy" -> "Comedia"
                "crime" -> "Crimen"
                "documentary" -> "Documental"
                "drama" -> "Drama"
                "family" -> "Familia"
                "fantasy" -> "Fantasía"
                "history" -> "Historia"
                "horror" -> "Terror"
                "music" -> "Música"
                "mystery" -> "Misterio"
                "romance" -> "Romance"
                "sci-fi" -> "Ciencia Ficción"
                "sport" -> "Deporte"
                "thriller" -> "Suspenso"
                "war" -> "Guerra"
                "western" -> "Wéstern"
                else -> raw
            }
        }
    }

    fun audioLangLabel(canonicalCode: String, lang: AppLanguage): String = when (canonicalCode) {
        "pt" -> when (lang) {
            AppLanguage.EN -> "Portuguese"
            AppLanguage.PT -> "Português"
            AppLanguage.ES -> "Portugués"
        }
        "en" -> when (lang) {
            AppLanguage.EN -> "English"
            AppLanguage.PT -> "Inglês"
            AppLanguage.ES -> "Inglés"
        }
        "es" -> when (lang) {
            AppLanguage.EN -> "Spanish"
            AppLanguage.PT -> "Espanhol"
            AppLanguage.ES -> "Español"
        }
        "fr" -> when (lang) {
            AppLanguage.EN -> "French"
            AppLanguage.PT -> "Francês"
            AppLanguage.ES -> "Francés"
        }
        "de" -> when (lang) {
            AppLanguage.EN -> "German"
            AppLanguage.PT -> "Alemão"
            AppLanguage.ES -> "Alemán"
        }
        "it" -> when (lang) {
            AppLanguage.EN -> "Italian"
            AppLanguage.PT -> "Italiano"
            AppLanguage.ES -> "Italiano"
        }
        "ja" -> when (lang) {
            AppLanguage.EN -> "Japanese"
            AppLanguage.PT -> "Japonês"
            AppLanguage.ES -> "Japonés"
        }
        "ko" -> when (lang) {
            AppLanguage.EN -> "Korean"
            AppLanguage.PT -> "Coreano"
            AppLanguage.ES -> "Coreano"
        }
        "ru" -> when (lang) {
            AppLanguage.EN -> "Russian"
            AppLanguage.PT -> "Russo"
            AppLanguage.ES -> "Ruso"
        }
        "uk" -> when (lang) {
            AppLanguage.EN -> "Ukrainian"
            AppLanguage.PT -> "Ucraniano"
            AppLanguage.ES -> "Ucraniano"
        }
        "tr" -> when (lang) {
            AppLanguage.EN -> "Turkish"
            AppLanguage.PT -> "Turco"
            AppLanguage.ES -> "Turco"
        }
        "hi" -> "Hindi"
        "zh" -> when (lang) {
            AppLanguage.EN -> "Chinese"
            AppLanguage.PT -> "Chinês"
            AppLanguage.ES -> "Chino"
        }
        "ar" -> when (lang) {
            AppLanguage.EN -> "Arabic"
            AppLanguage.PT -> "Árabe"
            AppLanguage.ES -> "Árabe"
        }
        "pl" -> when (lang) {
            AppLanguage.EN -> "Polish"
            AppLanguage.PT -> "Polonês"
            AppLanguage.ES -> "Polaco"
        }
        "cs" -> when (lang) {
            AppLanguage.EN -> "Czech"
            AppLanguage.PT -> "Tcheco"
            AppLanguage.ES -> "Checo"
        }
        "nl" -> when (lang) {
            AppLanguage.EN -> "Dutch"
            AppLanguage.PT -> "Holandês"
            AppLanguage.ES -> "Neerlandés"
        }
        "sv" -> when (lang) {
            AppLanguage.EN -> "Swedish"
            AppLanguage.PT -> "Sueco"
            AppLanguage.ES -> "Sueco"
        }
        "da" -> when (lang) {
            AppLanguage.EN -> "Danish"
            AppLanguage.PT -> "Dinamarquês"
            AppLanguage.ES -> "Danés"
        }
        "fi" -> when (lang) {
            AppLanguage.EN -> "Finnish"
            AppLanguage.PT -> "Finlandês"
            AppLanguage.ES -> "Finés"
        }
        "no" -> when (lang) {
            AppLanguage.EN -> "Norwegian"
            AppLanguage.PT -> "Norueguês"
            AppLanguage.ES -> "Noruego"
        }
        "ro" -> when (lang) {
            AppLanguage.EN -> "Romanian"
            AppLanguage.PT -> "Romeno"
            AppLanguage.ES -> "Rumano"
        }
        "hu" -> when (lang) {
            AppLanguage.EN -> "Hungarian"
            AppLanguage.PT -> "Húngaro"
            AppLanguage.ES -> "Húngaro"
        }
        "el" -> when (lang) {
            AppLanguage.EN -> "Greek"
            AppLanguage.PT -> "Grego"
            AppLanguage.ES -> "Griego"
        }
        "he" -> when (lang) {
            AppLanguage.EN -> "Hebrew"
            AppLanguage.PT -> "Hebraico"
            AppLanguage.ES -> "Hebreo"
        }
        "th" -> when (lang) {
            AppLanguage.EN -> "Thai"
            AppLanguage.PT -> "Tailandês"
            AppLanguage.ES -> "Tailandés"
        }
        "id" -> when (lang) {
            AppLanguage.EN -> "Indonesian"
            AppLanguage.PT -> "Indonésio"
            AppLanguage.ES -> "Indonesio"
        }
        "ms" -> when (lang) {
            AppLanguage.EN -> "Malay"
            AppLanguage.PT -> "Malaio"
            AppLanguage.ES -> "Malayo"
        }
        "vi" -> when (lang) {
            AppLanguage.EN -> "Vietnamese"
            AppLanguage.PT -> "Vietnamita"
            AppLanguage.ES -> "Vietnamita"
        }
        "bg" -> when (lang) {
            AppLanguage.EN -> "Bulgarian"
            AppLanguage.PT -> "Búlgaro"
            AppLanguage.ES -> "Búlgaro"
        }
        "sk" -> when (lang) {
            AppLanguage.EN -> "Slovak"
            AppLanguage.PT -> "Eslovaco"
            AppLanguage.ES -> "Eslovaco"
        }
        "hr" -> when (lang) {
            AppLanguage.EN -> "Croatian"
            AppLanguage.PT -> "Croata"
            AppLanguage.ES -> "Croata"
        }
        "sr" -> when (lang) {
            AppLanguage.EN -> "Serbian"
            AppLanguage.PT -> "Sérvio"
            AppLanguage.ES -> "Serbio"
        }
        "sl" -> when (lang) {
            AppLanguage.EN -> "Slovenian"
            AppLanguage.PT -> "Esloveno"
            AppLanguage.ES -> "Esloveno"
        }
        "dual" -> when (lang) {
            AppLanguage.EN -> "Dual Audio"
            AppLanguage.PT -> "Dual Áudio"
            AppLanguage.ES -> "Audio Dual"
        }
        else -> canonicalCode
    }
}
