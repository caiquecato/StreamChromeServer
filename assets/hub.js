(function (root) {
    'use strict';
    const $ = id => document.getElementById(id);
    const t = key => (root.AppUI ? root.AppUI.translate(key) : key);
    const uiLang = () => ($('uiLanguage')?.value || document.documentElement?.lang || 'en').slice(0, 2).toLowerCase();

    let catalogData = { movies: [], series: [], continue_watching: [], featured: null, stats: {} };
    let favoritesList = [];
    let watchedKeys = new Set();
    function watchedKeyOf(item) {
        if (!item) return '';
        if (item.watched_key) return String(item.watched_key);
        if (item.imdb_id) return String(item.imdb_id);
        if (item.item_id || item.id) return `item:${item.item_id || item.id}`;
        if (item.series_key) return `series:${item.series_key}`;
        return '';
    }
    function isWatched(item) {
        const k = watchedKeyOf(item);
        return (!!k && watchedKeys.has(k)) || (item?.id && watchedKeys.has(`item:${item.id}`));
    }
    async function loadWatched() {
        try {
            const res = await callApi('/api/watched');
            watchedKeys = new Set(Array.isArray(res?.watched_keys) ? res.watched_keys : []);
        } catch { watchedKeys = new Set(); }
    }
    async function toggleWatchedItem(item, btn) {
        const key = watchedKeyOf(item);
        if (!key) return;
        try {
            const res = await callApi('/api/watched/toggle', { watched_key: key });
            watchedKeys = new Set(Array.isArray(res?.watched_keys) ? res.watched_keys : []);
            if (btn) {
                btn.textContent = res.watched ? `✓ ${t('Watched')}` : `○ ${t('Mark watched')}`;
                btn.setAttribute('aria-pressed', String(!!res.watched));
            }
            if (currentView === 'catalog') renderCatalog();
            else if (currentView === 'favorites') renderFavoritesView();
        } catch {}
    }
    function makeWatchedButton(item) {
        const w = isWatched(item);
        const btn = el('button', {
            type: 'button',
            className: 'btn btn-vlc episode-watched-btn',
            'aria-pressed': String(w),
            text: w ? `✓ ${t('Watched')}` : `○ ${t('Mark watched')}`,
            onClick: e => { e?.stopPropagation?.(); toggleWatchedItem(item, btn); },
        });
        return btn;
    }
    const lastSeasons = (() => {
        try { return JSON.parse(localStorage.getItem('sc_last_seasons') || '{}') || {}; } catch { return {}; }
    })();
    function rememberSeason(seriesKey, season) {
        if (!seriesKey || !season) return;
        lastSeasons[seriesKey] = Number(season);
        try { localStorage.setItem('sc_last_seasons', JSON.stringify(lastSeasons)); } catch {}
    }
    function favKeyOf(item) {
        if (!item) return '';
        if (item.fav_key) return String(item.fav_key);
        if (item.imdb_id) return String(item.imdb_id);
        if (item.series_key) return `series:${item.series_key}`;
        if (item.item_id || item.id) return `item:${item.item_id || item.id}`;
        return '';
    }
    function isFavorited(item) {
        const key = favKeyOf(item);
        return !!key && favoritesList.some(f => f.fav_key === key);
    }
    async function loadFavorites() {
        try {
            const res = await callApi('/api/favorites');
            favoritesList = Array.isArray(res?.favorites) ? res.favorites : [];
        } catch { favoritesList = []; }
    }
    async function toggleFavoriteItem(item, btn) {
        const key = favKeyOf(item);
        if (!key) return;
        try {
            const res = await callApi('/api/favorites/toggle', {
                fav_key: key,
                kind: item.kind === 'series' || (!item.id && item.series_key) ? 'series' : 'movie',
                imdb_id: item.imdb_id || '',
                series_key: item.series_key || '',
                item_id: item.item_id || item.id || '',
                title: item.title || item.series_title || key,
                year: item.year ? String(item.year) : '',
                poster_url: item.poster_url || item.poster || '',
            });
            favoritesList = Array.isArray(res?.favorites) ? res.favorites : [];
            if (btn) {
                btn.textContent = res.favorite ? `★ ${t('Favorited')}` : `☆ ${t('Favorite')}`;
                btn.setAttribute('aria-pressed', String(!!res.favorite));
            }
            if (currentView === 'catalog') renderCatalog();
            else if (currentView === 'favorites') renderFavoritesView();
        } catch {}
    }
    function makeFavoriteButton(item) {
        const fav = isFavorited(item);
        const btn = el('button', {
            type: 'button',
            className: 'btn btn-vlc',
            'aria-pressed': String(fav),
            text: fav ? `★ ${t('Favorited')}` : `☆ ${t('Favorite')}`,
            onClick: () => toggleFavoriteItem(item, btn),
        });
        return btn;
    }
    let discoverState = { kind: 'movie', catalogKey: '', catalogs: null, genre: '', items: [], loading: false, error: '', nextSkip: 0, hasMore: false, query: '' };
    let discoverRequest = 0;
    let discoverObserver = null;
    let localImdbSet = new Set();
    let currentView = 'catalog';
    let currentCatalogItemId = '';
    let currentNextEpisodeId = '';
    let currentAddonNextContext = null;
    let pendingResumeSeconds = 0;
    let progressTimer = null;
    let searchTimer = null;
    let currentImdbMeta = null;
    let downloadJobs = [];
    let downloadPollTimer = null;
    let lastCompletedSet = new Set();
    let activeModalType = '';
    let subModalCleanup = null;
    let subModalFocus = null;
    let mainModalFocus = null;
    let heroIndex = 0;
    let heroTimer = null;
    let carouselPaused = false;
    const catalogSources = new Map();

    function el(tag, attrs = {}, children = []) {
        const node = document.createElement(tag);
        for (const [k, v] of Object.entries(attrs)) {
            if (k === 'className') node.className = v;
            else if (k === 'text') node.textContent = v;
            else if (k.startsWith('on') && typeof v === 'function') node.addEventListener(k.slice(2).toLowerCase(), v);
            else if (v !== undefined && v !== null) node.setAttribute(k, String(v));
        }
        for (const ch of children) {
            if (ch !== null && ch !== undefined) node.append(typeof ch === 'string' ? document.createTextNode(ch) : ch);
        }
        return node;
    }

    function carouselIcon(playing) {
        const ns = 'http://www.w3.org/2000/svg';
        const svg = document.createElementNS(ns, 'svg');
        svg.setAttribute('viewBox', '0 0 24 24');
        svg.setAttribute('width', '20'); svg.setAttribute('height', '20');
        svg.setAttribute('aria-hidden', 'true');
        const path = document.createElementNS(ns, 'path');
        path.setAttribute('fill', 'currentColor');
        path.setAttribute('d', playing ? 'M6 4h4v16H6zM14 4h4v16h-4z' : 'M7 4v16l13-8z');
        svg.append(path); return svg;
    }

    function dotsIconSvg() {
        const ns = 'http://www.w3.org/2000/svg';
        const svg = document.createElementNS(ns, 'svg');
        svg.setAttribute('width', '16');
        svg.setAttribute('height', '16');
        svg.setAttribute('viewBox', '0 0 24 24');
        svg.setAttribute('fill', 'currentColor');
        svg.setAttribute('aria-hidden', 'true');
        for (const cx of [5, 12, 19]) {
            const c = document.createElementNS(ns, 'circle');
            c.setAttribute('cx', String(cx));
            c.setAttribute('cy', '12');
            c.setAttribute('r', '2');
            svg.append(c);
        }
        return svg;
    }

    async function callApi(path, body) {
        if (typeof root.api === 'function') return root.api(path, body);
        const res = await fetch(path, body === undefined ? {} : {
            method: 'POST', headers: { 'Content-Type': 'application/json', 'X-StreamChrome': '1' }, body: JSON.stringify(body),
        });
        const data = await res.json();
        if (!res.ok) throw new Error(data.error || 'Request failed.');
        return data;
    }

    function fmtDuration(sec) {
        if (!sec || sec <= 0) return '';
        const mins = Math.round(sec / 60);
        if (mins < 60) return `${mins} min`;
        return `${Math.floor(mins / 60)}h ${String(mins % 60).padStart(2, '0')}m`;
    }

    function fmtBytes(bytes) {
        const n = Number(bytes || 0);
        if (!n || n <= 0) return '0 MB';
        const gb = n / (1024 ** 3);
        if (gb >= 1) return `${gb.toFixed(2)} GB`;
        return `${Math.max(0.1, n / (1024 ** 2)).toFixed(1)} MB`;
    }

    function fmtEta(sec) {
        if (sec === null || sec === undefined || !Number.isFinite(Number(sec))) return '';
        const s = Math.max(0, Math.round(Number(sec)));
        const m = Math.floor(s / 60);
        const r = s % 60;
        if (m >= 60) return `${Math.floor(m / 60)}h ${String(m % 60).padStart(2, '0')}m`;
        if (m > 0) return `${m}m ${String(r).padStart(2, '0')}s`;
        return `${r}s`;
    }

    function setHubView(view) {
        currentView = view;
        if (view !== 'discover') discoverObserver?.disconnect();
        document.body.dataset.view = view;
        if ($('catalogView')) $('catalogView').hidden = view !== 'catalog';
        if ($('favoritesView')) $('favoritesView').hidden = view !== 'favorites';
        if ($('discoverView')) $('discoverView').hidden = view !== 'discover';
        if ($('settingsView')) $('settingsView').hidden = view !== 'settings';
        for (const [id, key] of [['navCatalog', 'catalog'], ['navFavorites', 'favorites'], ['navDiscover', 'discover'], ['navPlayer', 'player'], ['navSettings', 'settings']]) {
            const btn = $(id);
            if (btn) {
                if (key === view) btn.setAttribute('aria-current', 'page');
                else btn.removeAttribute('aria-current');
            }
        }
        if (view === 'settings') root.StreamSettings?.open();
        else if (view === 'favorites') loadFavorites().finally(renderFavoritesView);
        else if (view === 'catalog') saveCurrentProgress().finally(loadCatalog);
        else if (view === 'discover') {
            if (!discoverState.items.length || !discoverState.catalogs) loadDiscover();
            else renderDiscover();
        }
    }
    root.setHubView = setHubView;

    function makeMediaCard(item, { wide = false, isSeries = false, isDiscover = false, onClick, onDetails } = {}) {
        const btn = el('button', { type: 'button', className: 'media-card' + (wide ? ' wide-card' : ''), onClick });
        const thumb = el('div', { className: 'media-thumb' });
        const cinemetaBg = item.imdb_id ? `https://images.metahub.space/background/medium/${encodeURIComponent(item.imdb_id)}/img` : '';
        const imgUrl = wide
            ? (cinemetaBg || item.backdrop_url || item.poster_url || item.poster)
            : (item.poster_url || item.poster || item.backdrop_url);
        if (imgUrl) {
            const img = el('img', { src: imgUrl, alt: item.title || '', loading: 'lazy' });
            img.addEventListener('error', () => {
                if (wide && cinemetaBg && img.src === cinemetaBg && (item.backdrop_url || item.poster_url)) {
                    img.src = item.backdrop_url || item.poster_url;
                    return;
                }
                img.remove();
                thumb.append(el('span', { className: 'media-fallback-title', text: item.title || item.filename || '' }));
            });
            thumb.append(img);
        } else {
            thumb.append(el('span', { className: 'media-fallback-title', text: item.title || item.filename || '' }));
        }
        if (item.rating || item.imdb_rating) {
            const score = item.rating || item.imdb_rating;
            thumb.append(el('span', { className: 'media-badge', text: `IMDb ${score}` }));
        }
        if (isDiscover && item.imdb_id && localImdbSet.has(item.imdb_id)) {
            thumb.append(el('span', { className: 'media-badge media-badge-local', text: t('On Disk') }));
        }
        if (isWatched(item)) {
            thumb.append(el('span', { className: 'media-badge media-badge-watched', text: '✓' , title: t('Watched'), 'aria-label': t('Watched') }));
        }
        if (item.progress > 0.01 && item.progress < 0.96) {
            const bar = el('div', { className: 'media-progress' }, [
                el('span', { style: `width:${Math.round(item.progress * 100)}%` }),
            ]);
            thumb.append(bar);
        }
        const subParts = [];
        if (item.year) subParts.push(String(item.year));
        if (isSeries) {
            subParts.push(`${item.season_count || 1} ${t('Season(s)')} · ${item.episode_count || 0} ep.`);
        } else if (item.kind === 'episode') {
            subParts.push(`S${String(item.season || 1).padStart(2, '0')}E${String(item.episode || 1).padStart(2, '0')}`);
        } else if (item.height) {
            subParts.push(`${item.height}p`);
        }
        if (item.duration) subParts.push(fmtDuration(item.duration));
        const normTitle = s => String(s || '').toLowerCase().replace(/[^a-z0-9]/g, '');
        const cardTitle = (item.series_title && wide && normTitle(item.series_title) !== normTitle(item.title))
            ? `${item.series_title} · ${item.title}`
            : (item.series_title && item.kind === 'episode' ? item.series_title : (item.title || item.filename || ''));
        btn.append(
            thumb,
            el('span', { className: 'media-card-title', text: cardTitle }),
            el('span', { className: 'media-card-sub', text: subParts.join(' · ') }),
        );

        if (!isDiscover && onDetails) {
            const moreBtn = el('button', {
                type: 'button',
                className: 'media-more-btn',
                title: t('Details'),
                'aria-label': t('Details'),
                onClick: e => {
                    e.stopPropagation();
                    onDetails();
                },
            }, [dotsIconSvg()]);
            return el('div', { className: 'media-card-wrap' }, [btn, moreBtn]);
        }
        return btn;
    }

    function renderFavoritesView() {
        const container = $('favoritesView');
        if (!container) return;
        const rawTerm = ($('hubSearchInput')?.value || '').trim();
        const term = rawTerm.toLowerCase();
        const favs = favoritesList.filter(item => !term || `${item.title || ''} ${item.imdb_id || ''}`.toLowerCase().includes(term));
        if (!favs.length) {
            container.replaceChildren(el('div', { className: 'hub-empty-card' }, [
                el('h2', { text: t('Favorites') }),
                el('p', { text: t('Use ☆ Favorite on any movie or series to save it here.') }),
                el('div', { className: 'detail-actions' }, [
                    el('button', { type: 'button', className: 'btn btn-play', text: t('Explore Discover'), onClick: () => setHubView('discover') }),
                ]),
            ]));
            return;
        }
        container.replaceChildren(el('section', { className: 'hub-section' }, [
            el('div', { className: 'hub-section-head' }, [el('h2', { text: `★ ${t('Favorites')} (${favs.length})` })]),
            el('div', { className: 'poster-grid' }, favs.map(fav => makeMediaCard(fav, {
                isSeries: fav.kind === 'series',
                onClick: () => {
                    if (fav.series_key) openSeriesModal(fav.series_key);
                    else if (fav.item_id) playCatalogItem(fav.item_id, 0);
                    else if (fav.imdb_id) openImdbModal(fav.kind || 'movie', fav.imdb_id, '', fav.title || '', fav.year || '');
                },
                onDetails: () => {
                    if (fav.imdb_id) openImdbModal(fav.kind || 'movie', fav.imdb_id, '', fav.title || '', fav.year || '');
                    else if (fav.series_key) openLocalDetailModal({ series_key: fav.series_key, kind: 'series', title: fav.title });
                    else if (fav.item_id) openLocalDetailModal({ id: fav.item_id, kind: 'movie', title: fav.title });
                },
            }))),
        ]));
    }

    function renderCatalog() {
        clearTimeout(heroTimer);
        const container = $('catalogView');
        if (!container) return;
        const rawTerm = ($('hubSearchInput')?.value || '').trim();
        const term = rawTerm.toLowerCase();
        const filter = item => !term || `${item.title || ''} ${item.series_title || ''} ${item.filename || ''} ${item.imdb_id || ''}`.toLowerCase().includes(term);

        const movies = (catalogData.movies || []).filter(filter);
        const series = (catalogData.series || []).filter(filter);
        const cont = (catalogData.continue_watching || []).filter(filter);
        const children = [];

        if (!catalogData.movies?.length && !catalogData.series?.length) {
            children.push(el('div', { className: 'hub-empty-card' }, [
                el('h2', { text: t('Your library is ready') }),
                el('p', { text: t('Place movies and series in your library folders, download to your library, or explore Discover.') }),
                el('div', { className: 'hub-empty-paths' }, [
                    el('span', { text: catalogData.library_paths?.movies || catalogData.media_root || 'Filmes' }),
                    el('span', { text: catalogData.library_paths?.series || catalogData.media_root || 'Series' }),
                ]),
                el('div', { className: 'detail-actions' }, [
                    el('button', { type: 'button', className: 'btn btn-play', text: t('Explore Discover'), onClick: () => setHubView('discover') }),
                    el('button', { type: 'button', className: 'btn btn-vlc', text: t('Scan library'), onClick: () => rescanLibrary() }),
                ]),
            ]));
            container.replaceChildren(...children);
            return;
        }

        if (!term && catalogData.featured) {
            const heroes = catalogData.hero_items?.length ? catalogData.hero_items : [catalogData.featured];
            heroIndex %= heroes.length;
            const f = heroes[heroIndex];
            const metaParts = [];
            if (f.year) metaParts.push(String(f.year));
            if (f.rating) metaParts.push(`IMDb ${f.rating}`);
            if (f.height) metaParts.push(`${f.height}p`);
            if (f.video_codec) metaParts.push(String(f.video_codec).toUpperCase());
            if (f.duration) metaParts.push(fmtDuration(f.duration));

            const info = el('div', { className: 'hub-featured-info' }, [
                el('h1', { text: f.series_title ? `${f.series_title}` : (f.title || '') }),
                el('div', { className: 'hub-meta-line', text: metaParts.join(' · ') }),
                f.overview ? el('p', { className: 'hub-overview', text: f.overview }) : null,
                el('div', { className: 'hub-featured-actions' }, [
                    el('button', {
                        type: 'button', className: 'btn btn-play',
                        text: f.position > 10 ? t('Resume playback') : t('Watch now'),
                        onClick: () => playCatalogItem(f.id, f.position || 0),
                    }),
                    makeFavoriteButton({
                        kind: f.series_key ? 'series' : 'movie',
                        imdb_id: f.imdb_id || '',
                        series_key: f.series_key || '',
                        id: f.id || '',
                        title: f.series_title || f.title || '',
                        year: f.year ? String(f.year) : '',
                        poster_url: f.poster_url || '',
                    }),
                    makeWatchedButton({
                        imdb_id: f.imdb_id || '',
                        series_key: f.series_key || '',
                        id: f.id || '',
                    }),
                    f.series_key ? el('button', {
                        type: 'button', className: 'btn btn-vlc', text: t('Episodes'),
                        onClick: () => openSeriesModal(f.series_key),
                    }) : null,
                    el('button', {
                        type: 'button', className: 'btn btn-vlc', text: t('Details'),
                        onClick: () => openLocalDetailModal(f),
                    }),
                    el('button', {
                        type: 'button', className: 'btn btn-vlc', text: t('Open folder'),
                        onClick: () => openLocalItemFolder(f.series_key ? { series_key: f.series_key } : { id: f.id }),
                    }),
                ]),
            ]);
            const media = el('div', { className: 'hub-featured-media' });
            const heroBg = (f.imdb_id ? `https://images.metahub.space/background/large/${encodeURIComponent(f.imdb_id)}/img` : '') || f.backdrop_url || f.poster_url;
            let ambient = document.getElementById('scAmbientBg');
            if (!ambient) {
                ambient = document.createElement('div');
                ambient.id = 'scAmbientBg';
                ambient.setAttribute('aria-hidden', 'true');
                document.body.prepend(ambient);
            }
            if (heroBg) {
                ambient.style.backgroundImage = `url("${heroBg}")`;
                const heroImg = el('img', { src: heroBg, alt: f.title || '' });
                heroImg.addEventListener('error', () => {
                    const fallback = f.backdrop_url || f.poster_url;
                    if (fallback && heroImg.src !== fallback) {
                        heroImg.src = fallback;
                        ambient.style.backgroundImage = `url("${fallback}")`;
                    } else {
                        heroImg.remove();
                    }
                });
                media.append(heroImg);
            }
            const changeHero = delta => { heroIndex = (heroIndex + delta + heroes.length) % heroes.length; renderCatalog(); };
            const controls = heroes.length > 1 ? el('div', {className: 'hero-controls'}, [
                el('button', {type: 'button', 'aria-label': t('Previous feature'), text: '‹', onClick: () => changeHero(-1)}),
                el('span', {className: 'notice', text: `${heroIndex + 1} / ${heroes.length}`}),
                el('button', {type: 'button', 'aria-label': t('Next feature'), text: '›', onClick: () => changeHero(1)}),
                el('button', {type: 'button', 'aria-label': t(carouselPaused ? 'Resume carousel' : 'Pause carousel'), 'aria-pressed': String(carouselPaused),  onClick: () => { carouselPaused = !carouselPaused; renderCatalog(); }}, [carouselIcon(!carouselPaused)]),
            ]) : null;
            const feature = el('section', { className: 'hub-featured' }, [info, media, controls]);
            children.push(feature);
            if (heroes.length > 1 && !carouselPaused && !root.matchMedia?.('(prefers-reduced-motion: reduce)').matches) {
                const scheduleHero = () => { heroTimer = setTimeout(() => {
                    if (currentView !== 'catalog') return;
                    if (document.hidden) { scheduleHero(); return; }
                    if (feature.matches(':hover, :focus-within')) { scheduleHero(); return; }
                    heroIndex = (heroIndex + 1) % heroes.length;
                    renderCatalog();
                }, 8000); };
                scheduleHero();
            }
        }

        if (cont.length) {
            children.push(el('section', { className: 'hub-section' }, [
                el('div', { className: 'hub-section-head' }, [el('h2', { text: t('Continue watching') })]),
                el('div', { className: 'wide-grid' }, cont.map(item => makeMediaCard(item, {
                    wide: true,
                    onClick: () => playCatalogItem(item.id, item.position || 0),
                    onDetails: () => openLocalDetailModal(item),
                }))),
            ]));
        }

        const favs = favoritesList.filter(filter);
        if (favs.length) {
            children.push(el('section', { className: 'hub-section' }, [
                el('div', { className: 'hub-section-head' }, [el('h2', { text: `★ ${t('Favorites')} (${favs.length})` })]),
                el('div', { className: 'poster-grid' }, favs.map(fav => makeMediaCard(fav, {
                    isSeries: fav.kind === 'series',
                    onClick: () => {
                        if (fav.series_key) openSeriesModal(fav.series_key);
                        else if (fav.item_id) playCatalogItem(fav.item_id, 0);
                        else if (fav.imdb_id) openImdbModal(fav.kind || 'movie', fav.imdb_id, '', fav.title || '', fav.year || '');
                    },
                    onDetails: () => {
                        if (fav.imdb_id) openImdbModal(fav.kind || 'movie', fav.imdb_id, '', fav.title || '', fav.year || '');
                        else if (fav.series_key) openLocalDetailModal({ series_key: fav.series_key, kind: 'series', title: fav.title });
                        else if (fav.item_id) openLocalDetailModal({ id: fav.item_id, kind: 'movie', title: fav.title });
                    },
                }))),
            ]));
        }

        if (movies.length) {
            children.push(el('section', { className: 'hub-section' }, [
                el('div', { className: 'hub-section-head' }, [
                    el('h2', { text: `${t('Movies')} (${movies.length})` }),
                    el('button', { type: 'button', className: 'btn btn-vlc', text: t('Scan library'), onClick: () => rescanLibrary() }),
                ]),
                el('div', { className: 'poster-grid' }, movies.map(item => makeMediaCard(item, {
                    onClick: () => playCatalogItem(item.id, item.position || 0),
                    onDetails: () => openLocalDetailModal(item),
                }))),
            ]));
        }

        if (series.length) {
            children.push(el('section', { className: 'hub-section' }, [
                el('div', { className: 'hub-section-head' }, [
                    el('h2', { text: `${t('TV Shows')} (${series.length})` }),
                    !movies.length ? el('button', { type: 'button', className: 'btn btn-vlc', text: t('Scan library'), onClick: () => rescanLibrary() }) : null,
                ]),
                el('div', { className: 'poster-grid' }, series.map(show => makeMediaCard(show, {
                    isSeries: true,
                    onClick: () => openSeriesModal(show.series_key),
                    onDetails: () => openLocalDetailModal({ ...show, kind: 'series' }),
                }))),
            ]));
        }

        if (!movies.length && !series.length && term) {
            children.push(el('div', { className: 'hub-empty-card' }, [
                el('h2', { text: t('No local matches for {query}').replace('{query}', rawTerm) }),
                el('p', { text: t('Search this title on Discover instead.') }),
                el('div', { className: 'detail-actions' }, [
                    el('button', { type: 'button', className: 'btn btn-play', text: t('Search in Discover'), onClick: () => { setHubView('discover'); loadDiscover(); } }),
                ]),
            ]));
        }

        container.replaceChildren(...children);
    }

    async function loadCatalog() {
        try {
            const lang = uiLang();
            const data = await callApi('/api/catalog' + (lang !== 'en' ? `?lang=${encodeURIComponent(lang)}` : ''));
            catalogData = data;
            localImdbSet = new Set([
                ...(data.movies || []).map(m => m.imdb_id).filter(Boolean),
                ...(data.series || []).map(s => s.imdb_id).filter(Boolean),
            ]);
            renderCatalog();
        } catch {
            // Keep view quiet if offline during transient restart.
        }
    }
    root.loadCatalog = loadCatalog;

    async function rescanLibrary() {
        try {
            const lang = uiLang();
            const data = await callApi('/api/catalog/scan' + (lang !== 'en' ? `?lang=${encodeURIComponent(lang)}` : ''), {});
            catalogData = data;
            renderCatalog();
            setTimeout(loadCatalog, 3500);
        } catch {}
    }

    function discoverCatalogOptions() {
        const blockedFilters = new Set(['lastVideosIds', 'calendarVideosIds', 'search']);
        return (discoverState.catalogs || []).filter(c => {
            const matchKind = discoverState.kind === 'other'
                ? !['movie', 'series', 'anime'].includes(c.kind) : c.kind === discoverState.kind;
            if (!matchKind) return false;
            return !(c.required_filters || []).some(f => blockedFilters.has(f));
        });
    }

    function activeDiscoverCatalog() {
        return discoverCatalogOptions().find(c => c.key === discoverState.catalogKey);
    }

    function selectDiscoverCatalog() {
        const options = discoverCatalogOptions();
        let selected = activeDiscoverCatalog();
        if (!selected) {
            selected = options[0];
            discoverState.catalogKey = selected?.key || '';
        }
        const genres = selected?.genres || [];
        if (!genres.includes(discoverState.genre)) discoverState.genre = '';
        if (selected?.required_filters?.includes('genre') && !discoverState.genre) {
            discoverState.genre = genres[0] || '';
        }
        return selected;
    }

    function renderDiscover() {
        const container = $('discoverView');
        if (!container) return;
        discoverObserver?.disconnect();
        const selected = activeDiscoverCatalog();
        const options = discoverCatalogOptions();
        const field = (label, select) => el('label', { className: 'discover-filter' }, [
            el('span', { text: t(label) }), select,
        ]);
        const typeSelect = el('select', { 'aria-label': t('Type'), onChange: e => {
            discoverState.kind = e.target.value;
            discoverState.catalogKey = '';
            discoverState.genre = '';
            loadDiscover();
        } }, [['movie', 'Movies'], ['series', 'Series'], ['other', 'Other'], ['anime', 'Anime']]
            .map(([value, label]) => el('option', { value, text: t(label) })));
        typeSelect.value = discoverState.kind;
        const catalogSelect = el('select', { 'aria-label': t('Catalog'), onChange: e => {
            discoverState.catalogKey = e.target.value;
            discoverState.genre = '';
            loadDiscover();
        } }, options.length ? options.map(c => el('option', {
            value: c.key, text: c.source === 'Cinemeta' ? t(c.name) : `${c.name} · ${c.source}`,
        })) : [el('option', { value: '', text: t('No catalogs available') })]);
        catalogSelect.value = discoverState.catalogKey;
        catalogSelect.disabled = !options.length;
        const genres = selected?.genres || [];
        const yearFilter = genres.length > 0 && genres.every(g => /^\d{4}$/.test(g));
        const genreLabel = yearFilter ? 'Year' : 'Genre';
        const genreSelect = el('select', { 'aria-label': t(genreLabel), onChange: e => {
            discoverState.genre = e.target.value;
            loadDiscover();
        } }, [
            ...(!selected?.required_filters?.includes('genre') ? [el('option', { value: '', text: t(yearFilter ? 'All years' : 'All genres') })] : []),
            ...genres.map(g => el('option', { value: g, text: t(g) })),
        ]);
        genreSelect.value = discoverState.genre;
        genreSelect.disabled = !selected?.genre_filter || !genres.length;
        const filters = el('div', { className: 'discover-filters' }, [
            field('Type', typeSelect), field('Catalog', catalogSelect), field(genreLabel, genreSelect),
        ]);
        let body;
        if (discoverState.loading && !discoverState.items.length) {
            body = el('p', { className: 'notice', role: 'status', text: t('Loading IMDb & Stremio catalog…') });
        } else if (discoverState.error && !discoverState.items.length) {
            body = el('div', { className: 'discover-notice', role: 'status' }, [
                el('p', { className: 'notice', text: discoverState.error }),
                el('button', { type: 'button', className: 'btn btn-vlc', text: t('Retry'), onClick: () => loadDiscover() }),
            ]);
        } else if (!selected) {
            body = el('p', { className: 'notice', text: t('No catalogs for this type. Configure an addon that provides this catalog in Settings.') });
        } else if (!discoverState.items.length) {
            const dq = String(discoverState.query || '').trim();
            body = el('p', { className: 'notice', text: dq ? t('No titles found for {query}. Try another title or IMDb ID (tt...).').replace('{query}', dq) : t('No titles found. Try another title or IMDb ID (tt...).') });
        } else {
            body = el('div', { className: 'poster-grid' }, discoverState.items.map(item => makeMediaCard(item, {
                isDiscover: true,
                onClick: () => {
                    if (['movie', 'series'].includes(item.kind) && (item.imdb_id || item.title)) {
                        openImdbModal(item.kind, item.imdb_id || '', '', item.title || '', item.year || '');
                    } else if (item.stremio_url?.startsWith('stremio:///detail/')) {
                        root.open(item.stremio_url, '_blank', 'noopener');
                    }
                },
            })));
        }
        const footer = el('div', {className: 'discover-pagination', role: 'status', 'aria-live': 'polite'});
        if (discoverState.items.length && (discoverState.hasMore || discoverState.error)) {
            if (discoverState.error) footer.append(el('p', {className:'notice', text: discoverState.error}));
            const more = el('button', {type: 'button', className: 'btn btn-vlc', text: t(discoverState.loading ? 'Loading…' : discoverState.error ? 'Retry' : 'Load more'), onClick: () => loadDiscover(true)});
            more.disabled = discoverState.loading;
            footer.append(more);
        }
        container.replaceChildren(filters, body, footer);
        if (currentView === 'discover' && discoverState.hasMore && !discoverState.loading && !discoverState.error && root.IntersectionObserver) {
            discoverObserver = new root.IntersectionObserver(entries => {
                if (entries.some(entry => entry.isIntersecting) && currentView === 'discover') loadDiscover(true);
            }, {rootMargin: '800px'});
            discoverObserver.observe(footer);
        }
        container.setAttribute('aria-busy', String(discoverState.loading));
    }

    async function loadDiscover(append = false) {
        append = append === true;
        if (append && (discoverState.loading || !discoverState.hasMore)) return;
        if (!append) { discoverState.items = []; discoverState.nextSkip = 0; discoverState.hasMore = false; }
        const request = ++discoverRequest;
        discoverState.loading = true;
        discoverState.error = '';
        renderDiscover();
        try {
            if (!discoverState.catalogs) {
                const data = await callApi('/api/discover/catalogs');
                if (request !== discoverRequest) return;
                discoverState.catalogs = data.catalogs || [];
            }
            const selected = selectDiscoverCatalog();
            if (!selected) { discoverState.items = []; return; }
            if (!append) discoverState.query = ($('hubSearchInput')?.value || '').trim();
            const q = discoverState.query;
            const params = new URLSearchParams({ kind: selected.kind, catalog_key: selected.key });
            if (append) params.set('skip', String(discoverState.nextSkip));
            if (q) params.set('q', q);
            if (discoverState.genre) params.set('genre', discoverState.genre);
            const data = await callApi('/api/discover?' + params);
            if (request !== discoverRequest) return;
            const incoming = data.items || [];
            const seen = new Set(discoverState.items.map(item => `${item.kind}:${item.id || item.imdb_id}`));
            const fresh = incoming.filter(item => { const key = `${item.kind}:${item.id || item.imdb_id}`; if (seen.has(key)) return false; seen.add(key); return true; });
            const offset = Number(data.next_skip);
            const nextSkip = Number.isFinite(offset) ? offset : discoverState.nextSkip + incoming.length;
            discoverState.hasMore = selected.pagination && data.has_more === true && nextSkip > discoverState.nextSkip && fresh.length > 0;
            discoverState.nextSkip = nextSkip;
            discoverState.items.push(...fresh);
        } catch (err) {
            if (request !== discoverRequest) return;
            if (!append) discoverState.items = [];
            discoverState.error = err.message || t('Could not load catalogs. Try again.');
        } finally {
            if (request === discoverRequest) {
                discoverState.loading = false;
                renderDiscover();
            }
        }
    }

    function openModal(titleText, bodyNodes, type = '') {
        closeSubModal();
        const backdrop = $('hubModalBackdrop');
        if (!backdrop) return;
        if (backdrop.hidden) mainModalFocus = document.activeElement;
        activeModalType = type;
        $('hubModalTitle').textContent = titleText;
        $('hubModalBody').replaceChildren(...bodyNodes);
        backdrop.hidden = false;
        for (const node of document.querySelectorAll('.topbar, .hub-stage, .workspace')) node.inert = true;
        $('hubModalClose')?.focus();
    }

    function closeModal() {
        closeSubModal();
        const backdrop = $('hubModalBackdrop');
        if (backdrop) backdrop.hidden = true;
        for (const node of document.querySelectorAll('.topbar, .hub-stage, .workspace')) node.inert = false;
        if (mainModalFocus?.isConnected) mainModalFocus.focus();
        mainModalFocus = null;
        activeModalType = '';
    }
    root.closeHubModal = closeModal;

    function closeSubModal() {
        subModalCleanup?.();
        subModalCleanup = null;
        if ($('hubSubModalBackdrop')) $('hubSubModalBackdrop').hidden = true;
        if ($('hubModalBackdrop')) $('hubModalBackdrop').inert = false;
        subModalFocus?.focus();
        subModalFocus = null;
    }
    root.closeHubSubModal = closeSubModal;

    function openSubModal(title, nodes, cleanup = null) {
        closeSubModal();
        subModalFocus = document.activeElement;
        subModalCleanup = cleanup;
        $('hubSubModalTitle').textContent = title;
        $('hubSubModalBody').replaceChildren(...nodes);
        $('hubSubModalBackdrop').hidden = false;
        $('hubModalBackdrop').inert = true;
        $('hubSubModalClose').focus();
    }

    async function openSeasonBatchOverlay(meta, season) {
        let active = true;
        let busy = false;
        const rows = season.episodes.map(ep => ({ep, selected: true, streams: [], choice: '', loading: true}));
        const list = el('div', {className: 'season-source-list'});
        const status = el('p', {className: 'notice', role: 'status'});
        const submit = el('button', {type: 'button', className: 'btn btn-play', disabled: 'disabled', text: t('Download selected')});
        const countReady = () => rows.filter(r => r.selected && r.choice && !r.queued).length;
        const fetchEpisodeStreams = async id => (await callApi(`/api/stremio/streams?kind=series&id=${encodeURIComponent(id)}`)).streams || [];
        const update = row => {
            row.check.checked = row.selected;
            row.check.disabled = busy || row.queued;
            if (row.renderedStreams !== row.streams || row.renderedLoading !== row.loading) {
                row.select.replaceChildren(
                    el('option', {value: '', text: row.loading ? t('Loading…') : t('Choose source')}),
                    ...row.streams.map(st => el('option', {value: st.stream_token, text: [st.resolution, st.pt_audio ? 'PT / Dual' : '', st.size_label, st.summary || st.name, st.filename].filter(Boolean).join(' · ')})),
                );
                row.renderedStreams = row.streams;
                row.renderedLoading = row.loading;
            }
            row.select.value = row.choice;
            row.select.disabled = busy || row.loading || row.queued || !row.selected || !row.streams.length;
            row.reloadBtn.disabled = busy || row.loading || row.queued;
            row.message.textContent = row.queued ? t('Queued') : t(row.queueError || row.error || '') || (!row.loading && !row.streams.length ? t('No playable HTTP/Debrid streams returned for this title.') : '');
            submit.textContent = `${t('Download selected')} (${countReady()})`;
            submit.disabled = busy || countReady() === 0;
        };
        for (const row of rows) {
            row.check = el('input', {type: 'checkbox', 'aria-label': `E${row.ep.episode}`});
            row.select = el('select', {'aria-label': `${t('Choose source')} · E${row.ep.episode}`});
            row.reloadBtn = el('button', {
                type: 'button',
                className: 'btn btn-vlc season-source-reload',
                text: t('Reload sources'),
            });
            row.message = el('p', {className: 'notice', role: 'status'});
            row.check.addEventListener('change', () => { row.selected = row.check.checked; update(row); });
            row.select.addEventListener('change', () => { row.choice = row.select.value; update(row); });
            row.reloadBtn.addEventListener('click', () => {
                if (busy || row.loading || row.queued) return;
                root.SeasonQueue.reloadRow(row, fetchEpisodeStreams, update, () => active);
            });
            row.node = el('div', {className: 'season-source-row'}, [
                el('div', {className: 'season-source-head'}, [
                    el('label', {className: 'check-label'}, [row.check, el('span', {text: `E${String(row.ep.episode).padStart(2, '0')} · ${row.ep.title}`})]),
                    row.reloadBtn,
                ]),
                row.select, row.message,
            ]);
            list.append(row.node);
            update(row);
        }
        submit.addEventListener('click', async () => {
            if (busy) return;
            busy = true;
            rows.forEach(update);
            await root.SeasonQueue.queueSelected(rows, async (st, ep) => {
                let chosen = st;
                try {
                    const fresh = await fetchEpisodeStreams(ep.id);
                    chosen = root.SeasonQueue.refreshedChoice(st, fresh);
                } catch {
                    chosen = st;
                }
                await callApi('/api/library/download', {
                    stream_token: chosen.stream_token, kind: 'series', title: meta.title, year: meta.year,
                    season: ep.season, episode: ep.episode, episode_title: ep.title,
                    filename: chosen.filename, imdb_id: meta.imdb_id,
                });
            }, update);
            busy = false;
            if (active) {
                rows.forEach(update);
                status.textContent = `${t('Queued')}: ${rows.filter(r => r.queued).length} / ${rows.length}`;
            }
            await refreshLibraryDownloads();
        });
        openSubModal(`${meta.title} · ${t('Download season')} ${season.season}`, [
            el('p', {className: 'notice', text: t('Select a source for each episode, then download the selected episodes.')}),
            list, submit, status,
        ], () => { active = false; });
        await root.SeasonQueue.loadSources(rows, fetchEpisodeStreams, update, () => active);
    }

    async function openLocalItemFolder(payload) {
        try {
            await callApi('/api/catalog/open-folder', payload);
        } catch (err) {
            if ($('playerStatus')) root.AppUI?.text($('playerStatus'), err.message);
        }
    }

    async function openLocalDetailModal(item) {
        openModal(item.title || t('Details'), [el('p', { className: 'notice', text: t('Loading details…') })], 'details');
        try {
            const isSeries = item.kind === 'series' || (!item.id && item.series_key);
            const lang = uiLang();
            const qs = (isSeries
                ? `series_key=${encodeURIComponent(item.series_key)}`
                : `id=${encodeURIComponent(item.id)}`) + (lang !== 'en' ? `&lang=${encodeURIComponent(lang)}` : '');
            const d = await callApi('/api/catalog/details?' + qs);

            const ratingPills = [];
            if (d.imdb_rating) {
                ratingPills.push(d.imdb_id
                    ? el('a', { className: 'rating-pill rating-pill-link', href: `https://www.imdb.com/title/${encodeURIComponent(d.imdb_id)}/`, target: '_blank', rel: 'noopener noreferrer' }, [el('span', { text: 'IMDb' }), `${d.imdb_rating} / 10`])
                    : el('span', { className: 'rating-pill' }, [el('span', { text: 'IMDb' }), `${d.imdb_rating} / 10`]));
            }
            const rtUrl = `https://www.rottentomatoes.com/search?search=${encodeURIComponent(d.title || '')}`;
            if (d.rt_critics) ratingPills.push(el('a', { className: 'rating-pill rating-pill-link', href: rtUrl, target: '_blank', rel: 'noopener noreferrer' }, [el('span', { text: t('Rotten Tomatoes (Critics)') }), d.rt_critics]));
            if (d.rt_audience) ratingPills.push(el('a', { className: 'rating-pill rating-pill-link', href: rtUrl, target: '_blank', rel: 'noopener noreferrer' }, [el('span', { text: t('Rotten Tomatoes (Audience)') }), d.rt_audience]));

            const primaryBtn = isSeries
                ? el('button', { type: 'button', className: 'btn btn-play', text: t('Episodes'), onClick: () => openSeriesModal(d.series_key) })
                : el('button', { type: 'button', className: 'btn btn-play', text: t('Watch now'), onClick: () => { closeModal(); playCatalogItem(d.id, item.position || 0); } });

            const actions = [
                primaryBtn,
                makeFavoriteButton({
                    kind: isSeries ? 'series' : 'movie',
                    imdb_id: d.imdb_id || '',
                    series_key: d.series_key || '',
                    id: d.id || '',
                    title: d.title || item.title || '',
                    year: d.year ? String(d.year) : '',
                    poster_url: d.poster_url || '',
                }),
                makeWatchedButton({
                    imdb_id: d.imdb_id || '',
                    series_key: d.series_key || '',
                    id: d.id || '',
                }),
                el('button', {
                    type: 'button', className: 'btn btn-vlc', text: t('Open folder'),
                    onClick: () => openLocalItemFolder(isSeries ? { series_key: d.series_key } : { id: d.id }),
                }),
            ];
            if (d.imdb_id) {
                actions.push(el('button', {
                    type: 'button', className: 'btn btn-vlc', text: t('View in Discover'),
                    onClick: () => openImdbModal(isSeries ? 'series' : 'movie', d.imdb_id),
                }));
            }

            const hero = el('div', { className: 'detail-hero' }, [
                d.poster_url ? el('img', { className: 'detail-poster', src: d.poster_url, alt: '' }) : el('div', { className: 'detail-poster' }),
                el('div', { className: 'detail-info' }, [
                    el('div', { className: 'hub-meta-line', text: [d.year, d.genres, isSeries ? `${d.season_count} ${t('Season(s)')} · ${d.episode_count} ep.` : fmtDuration(d.duration)].filter(Boolean).join(' · ') }),
                    ratingPills.length ? el('div', { className: 'rating-pills' }, ratingPills) : null,
                    d.overview ? el('p', { className: 'notice', text: d.overview }) : null,
                    d.director ? el('div', { className: 'notice', text: `${t('Director')}: ${d.director}` }) : null,
                    d.cast_text ? el('div', { className: 'notice', text: `${t('Cast')}: ${d.cast_text}` }) : null,
                    el('div', { className: 'detail-actions' }, actions),
                ]),
            ]);

            const specs = [
                [t('Resolution'), d.resolution_label || (d.height ? `${d.height}p` : '—')],
                [t('Bitrate'), d.bitrate_label || '—'],
                [t('Duration'), fmtDuration(d.duration) || '—'],
                [t('Video Codec'), [d.video_profile || String(d.video_codec || '').toUpperCase(), d.fps].filter(Boolean).join(' · ') || '—'],
                [t('Audio Tracks'), d.audio_summary || '—'],
                [t('Size'), d.size_label || '—'],
                d.subtitle_summary || d.sidecar_count
                    ? [t('Subtitles'), [d.subtitle_summary, d.sidecar_count ? `${d.sidecar_count} ${t('local sub(s)')}` : ''].filter(Boolean).join(' · ')]
                    : null,
            ].filter(Boolean);

            const specsGrid = el('div', { className: 'specs-grid' }, specs.map(([label, val]) => el('div', { className: 'spec-box' }, [
                el('span', { className: 'spec-label', text: label }),
                el('span', { className: 'spec-value', text: val }),
            ])));

            openModal(`${d.title}${d.year ? ` (${d.year})` : ''}`, [hero, el('h3', { text: t('Technical Specifications') }), specsGrid], 'details');
        } catch (err) {
            openModal(item.title || t('Details'), [el('p', { className: 'notice', 'data-error': 'true', text: err.message })], 'details');
        }
    }

    function updateDownloadButtonsInDom() {
        const byToken = new Map();
        for (const job of downloadJobs) {
            if (job.stream_token) byToken.set(job.stream_token, job);
        }
        for (const btn of document.querySelectorAll('[data-dl-token]')) {
            const job = byToken.get(btn.dataset.dlToken);
            if (!job) continue;
            if (job.state === 'queued') {
                btn.textContent = t('Queued');
                btn.disabled = true;
            } else if (job.state === 'downloading') {
                const pct = job.total > 0 ? Math.min(99, Math.round((job.downloaded / job.total) * 100)) : 0;
                btn.textContent = `${t('Downloading')} ${pct}%`;
                btn.disabled = true;
            } else if (job.state === 'complete') {
                btn.textContent = t('Downloaded');
                btn.disabled = true;
            } else if (job.state === 'failed') {
                btn.textContent = t('Download to library');
                btn.disabled = false;
            }
        }
    }

    function updateDownloadsBadge() {
        const badge = $('downloadsBadge');
        if (!badge) return;
        const active = downloadJobs.filter(j => j.state === 'queued' || j.state === 'downloading');
        if (!active.length) {
            badge.hidden = true;
            badge.textContent = '0';
            return;
        }
        const totalBytes = active.reduce((acc, j) => acc + (j.total || 0), 0);
        const dlBytes = active.reduce((acc, j) => acc + (j.downloaded || 0), 0);
        const pct = totalBytes > 0 ? Math.round((dlBytes / totalBytes) * 100) : 0;
        badge.textContent = pct > 0 ? `${active.length} · ${pct}%` : String(active.length);
        badge.hidden = false;
    }

    function ensureDownloadPolling() {
        const hasActive = downloadJobs.some(j => j.state === 'queued' || j.state === 'downloading');
        if (hasActive && !downloadPollTimer) {
            downloadPollTimer = setInterval(refreshLibraryDownloads, 1500);
        } else if (!hasActive && downloadPollTimer) {
            clearInterval(downloadPollTimer);
            downloadPollTimer = null;
        }
    }

    async function refreshLibraryDownloads() {
        try {
            const data = await callApi('/api/library/downloads');
            downloadJobs = data.jobs || [];
            updateDownloadsBadge();
            updateDownloadButtonsInDom();

            let newCompletion = false;
            for (const j of downloadJobs) {
                if (j.state === 'complete' && !lastCompletedSet.has(j.id)) {
                    lastCompletedSet.add(j.id);
                    newCompletion = true;
                }
            }
            if (newCompletion) loadCatalog();
            if (activeModalType === 'downloads' && !$('hubModalBackdrop')?.hidden) {
                renderDownloadsModalBody();
            }
            ensureDownloadPolling();
        } catch {
            ensureDownloadPolling();
        }
    }

    function renderDownloadsModalBody() {
        const body = $('hubModalBody');
        if (!body) return;
        if (!downloadJobs.length) {
            body.replaceChildren(el('p', {
                className: 'notice',
                text: t('No downloads yet. Open a title in Discover and choose Download to library.'),
            }));
            return;
        }

        const hasFinished = downloadJobs.some(j => !['queued', 'downloading', 'paused'].includes(j.state));
        const headerBar = el('div', { className: 'hub-section-head' }, [
            el('span', { className: 'notice', text: t('Saved to your library and indexed in Catalog + Jellyfin.') }),
            hasFinished ? el('button', {
                type: 'button', className: 'btn btn-vlc', text: t('Clear finished'),
                onClick: async () => {
                    await callApi('/api/library/download/clear', {});
                    await refreshLibraryDownloads();
                },
            }) : null,
        ]);

        const prevScrollTop = body.querySelector('.dl-list')?.scrollTop || 0;
        const list = el('div', { className: 'dl-list' }, downloadJobs.map(job => {
            const pct = job.state === 'complete' ? 100 : (job.total > 0 ? Math.min(99, Math.round((job.downloaded / job.total) * 100)) : 0);
            const stateLabel = job.state === 'queued' ? t('Queued')
                : job.state === 'downloading' ? t('Downloading')
                : job.state === 'paused' ? t('Paused')
                : job.state === 'complete' ? t('Downloaded')
                : job.state === 'cancelled' ? t('Cancelled')
                : t('Failed');
            const speedMb = job.speed > 0 ? `${(job.speed / (1024 * 1024)).toFixed(1)} MB/s` : '';
            const etaText = job.state === 'downloading' && job.eta ? `ETA ${fmtEta(job.eta)}` : '';
            const sizeText = job.total > 0 ? `${fmtBytes(job.downloaded)} / ${fmtBytes(job.total)}` : fmtBytes(job.downloaded);

            const jobActions = [];
            if (job.state === 'queued' || job.state === 'downloading') {
                jobActions.push(el('button', {
                    type: 'button', className: 'btn btn-vlc', text: t('Pause'),
                    onClick: async () => {
                        await callApi('/api/library/download/pause', { id: job.id });
                        loadFavorites();
        loadWatched();
        refreshLibraryDownloads();
                    },
                }));
                jobActions.push(el('button', {
                    type: 'button', className: 'btn btn-vlc', text: t('Cancel'),
                    onClick: async () => {
                        await callApi('/api/library/download/cancel', { id: job.id });
                        loadFavorites();
        loadWatched();
        refreshLibraryDownloads();
                    },
                }));
            } else if (job.state === 'paused' || job.state === 'failed') {
                jobActions.push(el('button', {
                    type: 'button', className: 'btn btn-play', text: t('Resume'),
                    onClick: async () => {
                        await callApi('/api/library/download/resume', { id: job.id });
                        loadFavorites();
        loadWatched();
        refreshLibraryDownloads();
                    },
                }));
                jobActions.push(el('button', {
                    type: 'button', className: 'btn btn-vlc', text: t('Cancel'),
                    onClick: async () => {
                        await callApi('/api/library/download/cancel', { id: job.id });
                        loadFavorites();
        loadWatched();
        refreshLibraryDownloads();
                    },
                }));
            } else if (job.state === 'complete' && job.catalog_item_id) {
                jobActions.push(el('button', {
                    type: 'button', className: 'btn btn-play', text: t('Watch downloaded'),
                    onClick: () => { closeModal(); playCatalogItem(job.catalog_item_id, 0); },
                }));
                jobActions.push(el('button', {
                    type: 'button', className: 'btn btn-vlc', text: t('Open folder'),
                    onClick: () => openLocalItemFolder({ id: job.catalog_item_id }),
                }));
            }

            const jobHeading = `${job.title}${job.subtitle ? ` · ${job.subtitle}` : ''}`;
            return el('div', { className: 'dl-job-card' }, [
                el('div', { className: 'dl-job-top' }, [
                    el('div', { className: 'dl-job-info' }, [
                        el('div', { className: 'episode-row-title', text: jobHeading, title: jobHeading }),
                        el('div', { className: 'stream-filename', text: job.rel_path, title: job.rel_path }),
                    ]),
                    jobActions.length ? el('div', { className: 'dl-job-actions' }, jobActions) : el('span', { className: 'stream-tag', text: stateLabel }),
                ]),
                el('div', { className: 'dl-progress-bar' }, [
                    el('div', { className: 'dl-progress-fill', style: `width:${pct}%` }),
                ]),
                el('div', { className: 'dl-job-meta' }, [
                    el('span', { text: `${stateLabel} · ${pct}%` }),
                    el('span', { text: [sizeText, speedMb, etaText, job.error].filter(Boolean).join(' · ') }),
                ]),
            ]);
        }));

        body.replaceChildren(headerBar, list);
        list.scrollTop = prevScrollTop;
    }

    async function openDownloadsModal() {
        openModal(t('Downloads'), [el('p', { className: 'notice', text: t('Loading downloads…') })], 'downloads');
        await refreshLibraryDownloads();
        if (activeModalType === 'downloads') renderDownloadsModalBody();
    }
    root.openDownloadsModal = openDownloadsModal;

    async function enqueueStreamDownload(st, meta, epObj, btn) {
        if (!st?.stream_token) return;
        btn.disabled = true;
        btn.textContent = t('Queued');
        try {
            await callApi('/api/library/download', {
                stream_token: st.stream_token,
                kind: meta.kind,
                title: meta.title,
                year: meta.year,
                season: epObj?.season,
                episode: epObj?.episode,
                episode_title: epObj?.title,
                filename: st.filename,
                imdb_id: meta.imdb_id,
            });
            await refreshLibraryDownloads();
        } catch (err) {
            btn.disabled = false;
            btn.textContent = t('Download to library');
            if ($('playerStatus')) root.AppUI?.text($('playerStatus'), err.message);
        }
    }

    function findNextEpisodeObj(meta, currentEp) {
        if (!meta?.seasons?.length || !currentEp) return null;
        const flat = [];
        for (const s of meta.seasons) {
            for (const ep of (s.episodes || [])) flat.push(ep);
        }
        const idx = flat.findIndex(e => e.id === currentEp.id || (Number(e.season) === Number(currentEp.season) && Number(e.episode) === Number(currentEp.episode)));
        return idx >= 0 && idx + 1 < flat.length ? flat[idx + 1] : null;
    }

    async function playAddonStream(st, meta, epObj = null) {
        if (!st?.stream_token) return;
        currentNextEpisodeId = '';
        const nextEp = (meta?.kind === 'series' && epObj) ? findNextEpisodeObj(meta, epObj) : null;
        currentAddonNextContext = nextEp ? { meta, nextEp, bingeGroup: st.binge_group || '', preferPt: Boolean(st.pt_audio) } : null;
        if ($('nextEpisodeButton')) $('nextEpisodeButton').hidden = !currentAddonNextContext;

        closeModal();
        setHubView('player');
        const label = epObj ? `${meta.title} S${String(epObj.season).padStart(2, '0')}E${String(epObj.episode).padStart(2, '0')}` : (st.filename || meta.title || 'Stream');
        root.setPlayerLoading?.(true, label, t('Opening media…'));
        await root.loadDownloadedVideo?.(st.stream_token, label, 0);

        const sel = $('selectSub');
        if (sel && sel.options.length > 1 && !sel.value) {
            const ptOpt = Array.from(sel.options).find(o => o.value && /portug|pt-br|pob/i.test(o.textContent || ''));
            if (ptOpt) {
                sel.value = ptOpt.value;
                await root.onSubtitleChange?.();
            }
        }
    }

    async function openSeriesModal(seriesKey) {
        openModal(t('Loading…'), [el('p', { className: 'notice', text: t('Loading episodes…') })], 'series');
        try {
            const detail = await callApi('/api/catalog/series?key=' + encodeURIComponent(seriesKey));
            const seasons = detail.seasons || [];
            const savedSeason = Number(lastSeasons[detail.series_key] || 0);
            let activeSeason = seasons.some(s => s.season === savedSeason) ? savedSeason : (seasons[0]?.season || 1);
            const epList = el('div', { className: 'episode-list' });
            const pills = el('div', { className: 'hub-pills' });

            const drawEpisodes = () => {
                rememberSeason(detail.series_key, activeSeason);
                const seasonObj = seasons.find(s => s.season === activeSeason) || seasons[0];
                epList.replaceChildren(...(seasonObj?.episodes || []).map(ep => {
                    const row = el('button', { type: 'button', className: 'episode-row', onClick: () => { rememberSeason(detail.series_key, activeSeason); closeModal(); playCatalogItem(ep.id, ep.position || 0); } });
                    const thumb = ep.backdrop_url ? el('img', { className: 'episode-thumb', src: ep.backdrop_url, alt: '' }) : el('div', { className: 'episode-thumb' });
                    const text = el('div', {}, [
                        el('div', { className: 'episode-row-title', text: `E${String(ep.episode || 1).padStart(2, '0')} · ${ep.title || ep.filename}` }),
                        el('div', { className: 'episode-row-meta', text: [fmtDuration(ep.duration), ep.subtitles?.length ? `${ep.subtitles.length} ${t('local sub(s)')}` : ''].filter(Boolean).join(' · ') }),
                    ]);
                    row.append(thumb, text, makeWatchedButton({ id: ep.id }), el('span', { className: 'btn btn-play', text: ep.position > 10 ? t('Resume') : t('Play') }));
                    return row;
                }));
                for (const b of pills.querySelectorAll('button')) {
                    b.setAttribute('aria-pressed', String(Number(b.dataset.season) === activeSeason));
                }
            };

            pills.replaceChildren(...seasons.map(s => el('button', {
                type: 'button', 'data-season': s.season, text: `${t('Season')} ${s.season}`,
                onClick: () => { activeSeason = s.season; drawEpisodes(); },
            })));
            drawEpisodes();

            const hero = el('div', { className: 'detail-hero' }, [
                detail.poster_url ? el('img', { className: 'detail-poster', src: detail.poster_url, alt: '' }) : el('div', { className: 'detail-poster' }),
                el('div', { className: 'detail-info' }, [
                    el('div', { className: 'hub-meta-line', text: [detail.year, detail.rating ? `IMDb ${detail.rating}` : '', detail.cast_text].filter(Boolean).join(' · ') }),
                    detail.overview ? el('p', { className: 'notice', text: detail.overview }) : null,
                    el('div', { className: 'detail-actions' }, [
                        makeFavoriteButton({
                            kind: 'series',
                            imdb_id: detail.imdb_id || '',
                            series_key: detail.series_key || '',
                            title: detail.title || '',
                            year: detail.year ? String(detail.year) : '',
                            poster_url: detail.poster_url || '',
                        }),
                        el('button', { type: 'button', className: 'btn btn-vlc', text: t('Details'), onClick: () => openLocalDetailModal({ series_key: detail.series_key, kind: 'series', title: detail.title }) }),
                        el('button', { type: 'button', className: 'btn btn-vlc', text: t('Open folder'), onClick: () => openLocalItemFolder({ series_key: detail.series_key }) }),
                        detail.imdb_id ? el('button', { type: 'button', className: 'btn btn-vlc', text: t('View in Discover'), onClick: () => openImdbModal('series', detail.imdb_id) }) : null,
                    ]),
                ]),
            ]);
            openModal(detail.title || t('TV Shows'), [hero, pills, epList], 'series');
        } catch (err) {
            openModal(t('TV Shows'), [el('p', { className: 'notice', 'data-error': 'true', text: err.message })], 'series');
        }
    }

    async function openImdbModal(kind, imdbId, initialVideoId = '', fallbackTitle = '', fallbackYear = '') {
        openModal(t('Discover'), [el('p', { className: 'notice', text: t('Loading IMDb & Stremio metadata…') })], 'imdb');
        try {
            const params = new URLSearchParams({ kind, id: imdbId || '', streams: '0' });
            if (uiLang() !== 'en') params.set('lang', uiLang());
            if (fallbackTitle) params.set('title', fallbackTitle);
            if (fallbackYear) params.set('year', fallbackYear);
            const meta = await callApi('/api/imdb/meta?' + params);
            currentImdbMeta = meta;

            const actions = [];
            if (meta.local_matches?.length) {
                const firstLocal = meta.local_matches[0];
                actions.push(el('button', {
                    type: 'button', className: 'btn btn-play',
                    text: t('Watch local file'),
                    onClick: () => { closeModal(); playCatalogItem(firstLocal.id, 0); },
                }));
            }
            actions.push(makeFavoriteButton({
                kind: kind === 'series' ? 'series' : 'movie',
                imdb_id: meta.imdb_id || imdbId || '',
                title: meta.title || fallbackTitle || '',
                year: meta.year ? String(meta.year) : fallbackYear || '',
                poster_url: meta.poster || '',
            }));
            actions.push(el('a', { className: 'btn btn-vlc', href: meta.stremio_url, text: t('Open in Stremio') }));
            actions.push(el('button', {
                type: 'button', className: 'btn btn-vlc', text: t('Search Subtitles'),
                onClick: () => {
                    closeModal();
                    setHubView('player');
                    if (typeof root.setSidePanel === 'function') root.setSidePanel('subtitle');
                    if ($('searchTitle')) $('searchTitle').value = meta.imdb_id;
                    if ($('searchType')) { $('searchType').value = kind === 'series' ? 'series' : 'movie'; root.updateEpisodeFields?.(); }
                    root.searchSubtitles?.();
                },
            }));
            actions.push(el('a', { className: 'btn btn-vlc', href: meta.imdb_url, target: '_blank', rel: 'noopener noreferrer', text: 'IMDb' }));

            const hero = el('div', { className: 'detail-hero' }, [
                meta.poster ? el('img', { className: 'detail-poster', src: meta.poster, alt: '' }) : el('div', { className: 'detail-poster' }),
                el('div', { className: 'detail-info' }, [
                    el('div', { className: 'hub-meta-line', text: [meta.year, meta.runtime, meta.imdb_rating ? `IMDb ${meta.imdb_rating}` : '', (meta.genres || []).join(', ')].filter(Boolean).join(' · ') }),
                    meta.cast?.length ? el('div', { className: 'notice', text: `${t('Cast')}: ${meta.cast.join(', ')}` }) : null,
                    meta.description ? el('p', { className: 'notice', text: meta.description }) : null,
                    el('div', { className: 'detail-actions' }, actions),
                ]),
            ]);

            const streamTitle = el('h3', { text: t('Stremio Addon Streams') });
            const streamFilters = el('div', { className: 'hub-pills', hidden: 'hidden' });
            const streamHead = el('div', { className: 'stream-section-head' }, [streamTitle, streamFilters]);
            const streamList = el('div', { className: 'stream-list' });
            let loadedStreams = [];
            let activeFilter = 'all';
            let activeEp = null;
            let streamFetchGen = 0;

            let activeLang = 'all';
            const drawStreams = () => {
                if (!loadedStreams.length) {
                    streamFilters.hidden = true;
                    streamList.replaceChildren(el('p', { className: 'notice', text: t('No playable HTTP/Debrid streams returned for this title.') }));
                    return;
                }
                const counts = {
                    all: loadedStreams.length,
                    '4K': loadedStreams.filter(s => s.resolution === '4K').length,
                    '1080p': loadedStreams.filter(s => s.resolution === '1080p').length,
                };
                const langCounts = new Map();
                for (const s of loadedStreams) {
                    for (const l of (s.languages || [])) langCounts.set(l, (langCounts.get(l) || 0) + 1);
                }
                if (!counts[activeFilter] && activeFilter !== 'all') activeFilter = 'all';
                if (activeLang !== 'all' && !langCounts.has(activeLang)) activeLang = 'all';
                streamFilters.hidden = false;
                const sortedAudioLangs = Array.from(langCounts.entries()).sort((a, b) => b[1] - a[1]);
                const langSelect = sortedAudioLangs.length ? el('select', {
                    className: 'stream-lang-select',
                    'aria-label': t('Language'),
                    onChange: e => { activeLang = e.target.value; drawStreams(); },
                }, [
                    el('option', { value: 'all', text: t('All languages') }),
                    ...sortedAudioLangs.map(([lang, cnt]) => el('option', { value: lang, text: `${t(lang)} (${cnt})` })),
                ]) : null;
                if (langSelect) langSelect.value = activeLang;

                streamFilters.replaceChildren(
                    ...[
                        ['all', `${t('All sources')} (${counts.all})`],
                        counts['4K'] ? ['4K', `4K (${counts['4K']})`] : null,
                        counts['1080p'] ? ['1080p', `1080p (${counts['1080p']})`] : null,
                    ].filter(Boolean).map(([fKey, label]) => el('button', {
                        type: 'button', text: label, 'aria-pressed': String(activeFilter === fKey),
                        onClick: () => { activeFilter = fKey; drawStreams(); },
                    })),
                    ...(langSelect ? [langSelect] : []),
                );

                const visible = loadedStreams.filter(st => {
                    if (activeFilter === '4K' && st.resolution !== '4K') return false;
                    if (activeFilter === '1080p' && st.resolution !== '1080p') return false;
                    if (activeLang !== 'all' && !(st.languages || []).includes(activeLang)) return false;
                    return true;
                });

                streamList.replaceChildren(...visible.map(st => {
                    const langs = (st.languages || []).slice(0, 4);
                    const badges = [
                        st.resolution ? el('span', { className: st.resolution === '4K' ? 'stream-tag stream-tag-accent' : 'stream-tag', text: st.resolution }) : null,
                        st.cached ? el('span', { className: 'stream-tag', text: 'TB Instant' }) : null,
                        ...langs.map(l => el('span', { className: l === 'Portuguese' ? 'stream-tag stream-tag-accent' : 'stream-tag', text: t(l) })),
                        st.size_label ? el('span', { className: 'stream-tag', text: st.size_label }) : null,
                        el('span', { className: 'stream-tag', text: st.addon || 'Addon' }),
                    ].filter(Boolean);

                    const watchBtn = st.playable
                        ? el('button', {
                            type: 'button', className: 'btn btn-play', text: t('Watch now'),
                            onClick: () => playAddonStream(st, meta, activeEp),
                        })
                        : el('a', { className: 'btn btn-vlc', href: st.stremio_url, text: t('Open in Stremio') });

                    const dlBtn = st.playable
                        ? el('button', {
                            type: 'button', className: 'btn btn-vlc', 'data-dl-token': st.stream_token, text: t('Download to library'),
                            onClick: e => enqueueStreamDownload(st, meta, activeEp, e.currentTarget),
                        })
                        : null;

                    return el('div', { className: 'stream-card' }, [
                        el('div', { className: 'stream-card-main' }, [
                            el('div', { className: 'stream-badges' }, badges),
                            el('div', { className: 'stream-summary', text: st.summary || st.name }),
                            st.filename ? el('div', { className: 'stream-filename', text: st.filename }) : null,
                        ]),
                        el('div', { className: 'stream-actions' }, [watchBtn, dlBtn].filter(Boolean)),
                    ]);
                }));
                updateDownloadButtonsInDom();
            };

            const loadStreamsFor = async (videoId, epObj = null) => {
                if (epObj) {
                    openSubModal(`${meta.title} · S${String(epObj.season).padStart(2, '0')}E${String(epObj.episode).padStart(2, '0')}`, [streamHead, streamList], () => { streamFetchGen++; });
                }
                const gen = ++streamFetchGen;
                activeEp = epObj;
                streamTitle.textContent = epObj
                    ? `${t('Stremio Addon Streams')} · S${String(epObj.season).padStart(2, '0')}E${String(epObj.episode).padStart(2, '0')}`
                    : t('Stremio Addon Streams');
                streamFilters.hidden = true;
                streamList.replaceChildren(el('p', { className: 'notice', text: t('Fetching addon sources…') }));
                try {
                    const sData = await callApi(`/api/stremio/streams?kind=${encodeURIComponent(kind)}&id=${encodeURIComponent(videoId)}`);
                    if (gen !== streamFetchGen) return;
                    loadedStreams = sData.streams || [];
                    drawStreams();
                } catch (err) {
                    if (gen !== streamFetchGen) return;
                    streamList.replaceChildren(el('p', { className: 'notice', 'data-error': 'true', text: err.message }));
                }
            };

            const nodes = [hero];
            if (kind === 'series' && meta.seasons?.length) {
                let targetEp = null;
                if (initialVideoId) {
                    for (const s of meta.seasons) {
                        const hit = (s.episodes || []).find(ep => ep.id === initialVideoId);
                        if (hit) { targetEp = hit; break; }
                    }
                }
                if (!targetEp) targetEp = meta.seasons[0].episodes?.[0] || null;
                let sNum = targetEp ? targetEp.season : meta.seasons[0].season;
                const epWrap = el('div', { className: 'episode-list' });
                const sPills = el('div', { className: 'hub-pills' });
                const batchButton = el('button', {type: 'button', className: 'btn btn-play', onClick: () => openSeasonBatchOverlay(meta, meta.seasons.find(s => s.season === sNum))});
                let selectedEpId = targetEp ? targetEp.id : '';

                const drawS = () => {
                    batchButton.textContent = `${t('Download season')} ${sNum}`;
                    const sObj = meta.seasons.find(s => s.season === sNum) || meta.seasons[0];
                    epWrap.replaceChildren(...(sObj?.episodes || []).map(ep => {
                        const localMatch = (meta.local_matches || []).find(m => Number(m.season) === Number(ep.season) && Number(m.episode) === Number(ep.episode));
                        const row = el('div', { 'data-episode-id': ep.id, className: 'addon-row' + (ep.id === selectedEpId ? ' episode-row-active' : '') }, [
                            el('div', {}, [
                                el('div', { className: 'episode-row-title', text: `E${String(ep.episode).padStart(2, '0')} · ${ep.title}` }),
                                el('div', { className: 'episode-row-meta', text: ep.released || '' }),
                            ]),
                            el('div', { className: 'stream-actions' }, [
                                localMatch ? el('button', { type: 'button', className: 'btn btn-play', text: t('Watch local file'), onClick: () => { closeModal(); playCatalogItem(localMatch.id, 0); } }) : null,
                                el('button', {
                                    type: 'button', className: 'btn btn-vlc', text: t('Load streams / subs'),
                                    onClick: () => {
                                        selectedEpId = ep.id;
                                        for (const row of epWrap.children) {
                                            row.className = 'addon-row' + (row.dataset.episodeId === selectedEpId ? ' episode-row-active' : '');
                                        }
                                        loadStreamsFor(ep.id, ep);
                                    },
                                }),
                            ].filter(Boolean)),
                        ]);
                        return row;
                    }));
                    for (const b of sPills.querySelectorAll('button')) b.setAttribute('aria-pressed', String(Number(b.dataset.season) === sNum));
                };
                sPills.replaceChildren(...meta.seasons.map(s => el('button', {
                    type: 'button', 'data-season': s.season, text: `${t('Season')} ${s.season}`,
                    onClick: () => { sNum = s.season; drawS(); },
                })));
                drawS();
                nodes.push(el('p', { className: 'notice', text: t('Click an episode below to load watch and download sources.') }), sPills, batchButton, epWrap);
                if (initialVideoId && targetEp) setTimeout(() => loadStreamsFor(targetEp.id, targetEp), 0);
            } else {
                setTimeout(() => loadStreamsFor(meta.imdb_id, null), 0);
            }

            if (kind !== 'series') nodes.push(streamHead, streamList);
            openModal(`${meta.title} (${meta.imdb_id})`, nodes, 'imdb');
        } catch (err) {
            openModal(t('Discover'), [el('p', { className: 'notice', 'data-error': 'true', text: err.message })], 'imdb');
        }
    }

    async function openAddonsModal() {
        openModal(t('Addons'), [el('p', { className: 'notice', text: t('Loading…') })], 'addons');
        try {
            const data = await callApi('/api/stremio/addons');
            const list = el('div', { className: 'episode-list addon-list' });
            const status = el('p', { className: 'notice', role: 'status', 'aria-live': 'polite' });
            const input = el('input', { type: 'url', className: 'url-input', id: 'addonManifestUrl', 'aria-label': t('Manifest URL'), required: 'required', autocomplete: 'off', placeholder: 'https://.../manifest.json' });

            const draw = addons => {
                if (!addons.length) {
                    list.replaceChildren(el('p', { className: 'notice', text: t('No Stremio addons configured yet. Paste any addon manifest.json URL above.') }));
                    return;
                }
                list.replaceChildren(...addons.map(a => el('div', { className: 'addon-row' }, [
                    el('div', {}, [
                        el('div', { className: 'episode-row-title', text: a.name }),
                        el('div', { className: 'episode-row-meta', text: a.masked_url || '' }),
                    ]),
                    el('button', {
                        type: 'button', className: 'btn btn-vlc', text: t('Remove'),
                        'aria-label': `${t('Remove')} ${a.name || t('Addon')}`,
                        onClick: async e => {
                            const button = e.currentTarget || e.target;
                            button.disabled = true;
                            status.textContent = '';
                            try {
                                const res = await callApi('/api/stremio/addons', { action: 'remove', key: a.key });
                                discoverState.catalogs = null;
                                draw(res.addons || []);
                            } catch (err) {
                                status.textContent = err.message;
                            } finally { button.disabled = false; }
                        },
                    }),
                ])));
            };
            draw(data.addons || []);

            const addButton = el('button', { type: 'submit', className: 'btn btn-play', text: t('Add addon') });
            const addForm = el('form', {
                className: 'addon-form',
                onSubmit: async e => {
                    e.preventDefault();
                    addButton.disabled = true;
                    status.textContent = t('Validating addon manifest…');
                    try {
                        const res = await callApi('/api/stremio/addons', { action: 'add', url: input.value.trim() });
                        input.value = '';
                        status.textContent = t('Addon added.');
                        discoverState.catalogs = null;
                        draw(res.addons || []);
                    } catch (err) {
                        status.textContent = err.message;
                    } finally { addButton.disabled = false; }
                },
            }, [el('label', { for: 'addonManifestUrl', text: t('Manifest URL') }), el('div', { className: 'addon-form-row' }, [input, addButton])]);

            openModal(t('Addons'), [
                el('p', { className: 'notice', text: t('Configure Stremio addon manifest.json URLs to query HTTP streams directly inside StreamChrome Server.') }),
                addForm,
                status,
                list,
            ], 'addons');
        } catch (err) {
            openModal(t('Addons'), [el('p', { className: 'notice', text: err.message })], 'addons');
        }
    }

    root.openAddonsModal = openAddonsModal;

    function qrBlock(url) {
        const wrap = el('div', { className: 'qr-wrap' });
        if (root.QrSvg && url) wrap.append(root.QrSvg.renderSvgElement(url, 132));
        const input = el('input', { type: 'text', value: url, readonly: 'readonly' });
        const copyBtn = el('button', {
            type: 'button', className: 'btn btn-vlc', text: t('Copy'),
            onClick: () => {
                navigator.clipboard?.writeText(url);
                copyBtn.textContent = t('Copied');
                setTimeout(() => { copyBtn.textContent = t('Copy'); }, 1500);
            },
        });
        wrap.append(el('div', { className: 'remote-url-row', style: 'flex:1;min-width:200px' }, [input, copyBtn]));
        return wrap;
    }

    async function openRemoteModal() {
        openModal(t('TV & Remote Access'), [el('p', { className: 'notice', text: t('Loading network status…') })], 'remote');
        try {
            const info = await callApi('/api/network/info');

            const lanBox = el('div', { className: 'remote-box' }, [
                el('h3', { text: t('Home Wi-Fi (Smart TV TCL & Phone)') }),
                el('p', { className: 'notice', text: t('Install Jellyfin on your TCL TV (Google Play) or Streamyfin on Android and connect to:') }),
                qrBlock(info.jellyfin_lan_url),
                el('p', { className: 'notice', text: `${t('StreamChrome Web Hub (Browser / PWA)')}: ${info.hub_lan_url}` }),
                info.jellyfin?.jellyfin_password ? el('p', { className: 'notice', text: `Login Jellyfin: ${info.jellyfin.username || 'caique'} / ${info.jellyfin.jellyfin_password}` }) : null,
                el('div', { className: 'detail-actions' }, [
                    el('button', {
                        type: 'button', className: 'btn btn-play', text: t('Open Jellyfin TV catalog'),
                        onClick: () => openJellyfin(),
                    }),
                    el('button', {
                        type: 'button', className: 'btn btn-vlc', text: t('Allow TV in Windows Firewall'),
                        onClick: () => callApi('/api/system/firewall', {}),
                    }),
                    el('button', {
                        type: 'button', className: 'btn btn-vlc', text: t('Copy M3U Playlist'),
                        onClick: () => navigator.clipboard?.writeText(info.m3u_lan_url),
                    }),
                ]),
            ]);

            const statusMsg = el('p', { className: 'notice' });
            const pinInput = el('input', { type: 'password', placeholder: info.remote?.has_pin ? t('PIN configured (enter new to change)') : t('Set 4-16 char PIN') });
            const jfPwInput = el('input', { type: 'password', placeholder: t('New password for Jellyfin user caique') });

            const remoteBox = el('div', { className: 'remote-box' }, [
                el('h3', { text: t('Away from Home (Cloudflare HTTPS, no VPN)') }),
                el('p', { className: 'notice', text: t('Expose Jellyfin or StreamChrome Hub safely over HTTPS without Tailscale or router port forwarding.') }),
                el('div', { className: 'remote-url-row' }, [
                    pinInput,
                    el('button', {
                        type: 'button', className: 'btn btn-vlc', text: t('Save PIN'),
                        onClick: async () => {
                            try {
                                await callApi('/api/remote/pin', { pin: pinInput.value });
                                pinInput.value = '';
                                openRemoteModal();
                            } catch (e) { statusMsg.textContent = e.message; }
                        },
                    }),
                ]),
                el('div', { className: 'remote-url-row' }, [
                    jfPwInput,
                    el('button', {
                        type: 'button', className: 'btn btn-vlc', text: t('Set Jellyfin Pass'),
                        onClick: async () => {
                            try {
                                await callApi('/api/jellyfin/password', { password: jfPwInput.value });
                                jfPwInput.value = '';
                                statusMsg.textContent = t('Jellyfin password updated.');
                            } catch (e) { statusMsg.textContent = e.message; }
                        },
                    }),
                ]),
                el('div', { className: 'detail-actions' }, [
                    el('button', {
                        type: 'button', className: info.remote?.hub?.active ? 'btn btn-vlc' : 'btn btn-play',
                        text: info.remote?.hub?.active ? t('Stop Hub HTTPS Link') : t('Start Hub HTTPS Link'),
                        onClick: async () => {
                            statusMsg.textContent = t('Connecting Cloudflare Tunnel…');
                            try {
                                await callApi('/api/remote/toggle', { target: 'hub', enabled: !info.remote?.hub?.active });
                                openRemoteModal();
                            } catch (e) { statusMsg.textContent = e.message; }
                        },
                    }),
                    el('button', {
                        type: 'button', className: info.remote?.jellyfin?.active ? 'btn btn-vlc' : 'btn btn-play',
                        text: info.remote?.jellyfin?.active ? t('Stop Jellyfin HTTPS Link') : t('Start Jellyfin HTTPS Link'),
                        onClick: async () => {
                            statusMsg.textContent = t('Connecting Cloudflare Tunnel…');
                            try {
                                await callApi('/api/remote/toggle', { target: 'jellyfin', enabled: !info.remote?.jellyfin?.active });
                                openRemoteModal();
                            } catch (e) { statusMsg.textContent = e.message; }
                        },
                    }),
                ]),
                info.remote?.hub?.public_url ? qrBlock(info.remote.hub.public_url) : null,
                info.remote?.jellyfin?.public_url ? qrBlock(info.remote.jellyfin.public_url) : null,
                statusMsg,
            ]);

            openModal(t('TV & Remote Access'), [el('div', { className: 'remote-grid' }, [lanBox, remoteBox])], 'remote');
        } catch (err) {
            openModal(t('TV & Remote Access'), [el('p', { className: 'notice', 'data-error': 'true', text: err.message })], 'remote');
        }
    }
    root.openRemoteModal = openRemoteModal;

    async function playCatalogItem(itemId, startSeconds = 0) {
        try {
            setHubView('player');
            root.setPlayerLoading?.(true, t('Loading…'), t('Opening media…'));
            const data = await callApi('/api/catalog/open', { id: itemId });
            catalogSources.set(data.source, data.item_id || itemId);
            currentNextEpisodeId = data.next_episode_id || '';
            currentAddonNextContext = null;
            pendingResumeSeconds = Number(startSeconds || 0);
            if ($('nextEpisodeButton')) $('nextEpisodeButton').hidden = !currentNextEpisodeId;
            root.setPlayerLoading?.(true, data.filename || t('Loading…'), t('Reading duration, video and audio tracks…'));
            await root.loadDownloadedVideo?.(data.source, data.filename, pendingResumeSeconds > 10 ? pendingResumeSeconds : 0);
            if (data.local_subtitles?.length && typeof root.addSubtitle === 'function') {
                for (const sub of data.local_subtitles) {
                    root.addSubtitle('libsub-' + sub.id, sub.label, { url: '/api/catalog/subtitle?id=' + encodeURIComponent(sub.id) });
                }
                if ($('selectSub')) {
                    $('selectSub').value = 'libsub-' + data.local_subtitles[0].id;
                    await root.onSubtitleChange?.();
                }
            }
        } catch (err) {
            if ($('playerStatus')) root.AppUI?.text($('playerStatus'), err.message);
        }
    }
    root.playCatalogItem = playCatalogItem;

    async function saveCurrentProgress() {
        const video = $('mainVideo');
        if (!currentCatalogItemId || !video) return;
        const position = root.getPlaybackPosition ? root.getPlaybackPosition() : (video.currentTime || 0);
        const duration = root.getMovieDuration ? root.getMovieDuration() : (video.duration || 0);
        if (position >= 3 && Number.isFinite(position) && Number.isFinite(duration)) {
            await callApi('/api/catalog/progress', {id: currentCatalogItemId, position, duration}).catch(() => {});
        }
    }

    async function playNextAddonEpisode() {
        const ctx = currentAddonNextContext;
        if (!ctx?.nextEp) return;
        const btn = $('nextEpisodeButton');
        if (btn) btn.disabled = true;
        try {
            const data = await callApi(`/api/stremio/streams?kind=series&id=${encodeURIComponent(ctx.nextEp.id)}`);
            const playable = (data.streams || []).filter(s => s.playable);
            const best = playable.find(s => ctx.bingeGroup && s.binge_group === ctx.bingeGroup)
                || playable.find(s => ctx.preferPt && s.pt_audio)
                || playable[0];
            if (best) await playAddonStream(best, ctx.meta, ctx.nextEp);
            else if ($('playerStatus')) root.AppUI?.text($('playerStatus'), t('No playable HTTP/Debrid streams returned for this title.'));
        } catch (err) {
            if ($('playerStatus')) root.AppUI?.text($('playerStatus'), err.message);
        } finally {
            if (btn) btn.disabled = false;
        }
    }

    async function saveChosenSubtitleToLibrary() {
        const subId = $('searchResults')?.value;
        const src = root.getCurrentLocalSource?.();
        if (!src || !subId) {
            root.notice?.('searchStatus', 'Select a library video and a subtitle first.', true);
            return;
        }
        if ($('saveSubtitleLibraryButton')) $('saveSubtitleLibraryButton').disabled = true;
        try {
            await callApi('/api/subtitles/save', { source: src, subtitle_id: subId, language: $('searchLanguage')?.value || 'pt-BR' });
            root.notice?.('searchStatus', 'Subtitle saved next to the video for Jellyfin and TV.');
            loadCatalog();
        } catch (err) {
            root.notice?.('searchStatus', err.message, true);
        } finally {
            if ($('saveSubtitleLibraryButton')) $('saveSubtitleLibraryButton').disabled = !$('searchResults')?.value;
        }
    }
    root.saveChosenSubtitleToLibrary = saveChosenSubtitleToLibrary;

    async function changeDownloadCategory(category) {
        try {
            const data = await callApi('/api/download/category', { category });
            if ($('downloadFolder') && data.folder) root.AppUI?.text($('downloadFolder'), data.folder);
        } catch (err) {
            root.notice?.('downloadStatus', err.message, true);
        }
    }
    root.changeDownloadCategory = changeDownloadCategory;

    function openJellyfin() {
        const host = root.location?.hostname || '127.0.0.1';
        root.open(`${root.location?.protocol || 'http:'}//${host}:8096`, '_blank', 'noopener');
    }
    root.openJellyfin = openJellyfin;

    function initHub() {
        const searchInput = $('hubSearchInput');
        if (searchInput) {
            searchInput.addEventListener('input', () => {
                clearTimeout(searchTimer);
                if (currentView === 'catalog') renderCatalog();
            else if (currentView === 'favorites') renderFavoritesView();
                else if (currentView === 'discover') searchTimer = setTimeout(loadDiscover, 350);
            });
            searchInput.addEventListener('keydown', e => {
                if (e.key === 'Enter' && currentView === 'catalog' && searchInput.value.trim()) {
                    setHubView('discover');
                    loadDiscover();
                }
            });
        }

        const video = $('mainVideo');
        root.addEventListener('streamchrome:source-changing', () => {
            saveCurrentProgress();
            currentCatalogItemId = '';
        });
        root.addEventListener('streamchrome:media', e => {
            currentCatalogItemId = catalogSources.get(e.detail.source) || '';
        });
        if (video) {
            video.addEventListener('play', () => {
                clearInterval(progressTimer);
                progressTimer = setInterval(() => {
                    if (!currentCatalogItemId || video.paused) return;
                    saveCurrentProgress();
                }, 5000);
            });
            video.addEventListener('pause', () => {
                saveCurrentProgress();
            });
        }

        if ($('nextEpisodeButton')) {
            $('nextEpisodeButton').addEventListener('click', () => {
                if (currentNextEpisodeId) playCatalogItem(currentNextEpisodeId, 0);
                else if (currentAddonNextContext) playNextAddonEpisode();
            });
        }

        loadFavorites();
        loadWatched();
        refreshLibraryDownloads();

        root.addEventListener('streamchrome:preferences', () => {
            if (currentView === 'catalog') loadCatalog();
            else if (currentView === 'discover') renderDiscover();
        });
        root.addEventListener('keydown', e => {
            if (e.key === 'Escape') {
                if ($('hubSubModalBackdrop') && !$('hubSubModalBackdrop').hidden) closeSubModal();
                else closeModal();
                return;
            }
            const activeBackdrop = !$('hubSubModalBackdrop')?.hidden ? $('hubSubModalBackdrop') : !$('hubModalBackdrop')?.hidden ? $('hubModalBackdrop') : null;
            if (e.key === 'Tab' && activeBackdrop) {
                const controls = Array.from(activeBackdrop.querySelectorAll('button:not(:disabled), select:not(:disabled), input:not(:disabled), a[href]'));
                const first = controls[0], last = controls[controls.length - 1];
                if (!controls.includes(document.activeElement)) { e.preventDefault(); (e.shiftKey ? last : first)?.focus(); }
                else if (e.shiftKey && document.activeElement === first) { e.preventDefault(); last?.focus(); }
                else if (!e.shiftKey && document.activeElement === last) { e.preventDefault(); first?.focus(); }
            }
            if (activeBackdrop) return;
            if (currentView === 'player' || ['INPUT', 'SELECT', 'TEXTAREA'].includes(e.target?.tagName)) return;
            if (!['ArrowRight', 'ArrowLeft', 'ArrowDown', 'ArrowUp'].includes(e.key)) return;
            const cards = Array.from(document.querySelectorAll('.media-card, .episode-row')).filter(node => node.offsetParent !== null);
            if (!cards.length) return;
            e.preventDefault();
            const idx = cards.indexOf(document.activeElement);
            if (idx === -1) { cards[0].focus(); return; }
            const step = (e.key === 'ArrowRight' || e.key === 'ArrowDown') ? 1 : -1;
            const next = cards[(idx + step + cards.length) % cards.length];
            next.focus();
            next.scrollIntoView({ block: 'nearest' });
        });

        setHubView('catalog');
    }

    if (typeof document !== 'undefined' && typeof document.createElement === 'function') {
        initHub();
    }
})(typeof window !== 'undefined' ? window : globalThis);
