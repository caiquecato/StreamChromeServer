(function (root) {
    'use strict';
    async function loadSources(rows, fetchSources, changed, active) {
        let cursor = 0;
        async function worker() {
            while (cursor < rows.length && active()) {
                const row = rows[cursor++];
                await reloadRow(row, fetchSources, changed, active);
            }
        }
        await Promise.all(Array.from({length: Math.min(3, rows.length)}, worker));
    }
    async function reloadRow(row, fetchSources, changed, active) {
        const prevStreams = Array.isArray(row.streams) ? row.streams : [];
        const prevChosen = row.choice ? prevStreams.find(s => s.stream_token === row.choice) : null;
        row.loading = true;
        row.error = '';
        row.queueError = '';
        changed(row);
        try {
            row.streams = (await fetchSources(row.ep.id)).filter(s => s.playable && s.stream_token);
            row.choice = '';
            if (prevChosen) {
                try {
                    row.choice = refreshedChoice(prevChosen, row.streams).stream_token;
                } catch {
                    row.choice = '';
                }
            }
            row.error = '';
        } catch (err) {
            row.error = err.message;
            row.streams = [];
            row.choice = '';
        }
        row.loading = false;
        if (active()) changed(row);
    }
    async function queueSelected(rows, enqueue, changed) {
        for (const row of rows) {
            if (!row.selected || row.queued || !row.choice) continue;
            const stream = row.streams.find(s => s.stream_token === row.choice);
            if (!stream) continue;
            try {
                await enqueue(stream, row.ep);
                row.queued = true;
                row.queueError = '';
            } catch (err) { row.queueError = err.message; }
            changed(row);
        }
    }
    function refreshedChoice(chosen, sources) {
        const playable = sources.filter(source => source && source.playable);
        let match = playable.find(source => source.source_key && source.source_key === chosen.source_key);
        if (!match && chosen.filename) {
            match = playable.find(source =>
                source.filename === chosen.filename
                && (!chosen.addon || !source.addon || source.addon === chosen.addon)
                && (!chosen.size_bytes || !source.size_bytes || source.size_bytes === chosen.size_bytes),
            );
        }
        if (!match && chosen.name && chosen.summary) {
            match = playable.find(source =>
                (!chosen.addon || !source.addon || source.addon === chosen.addon)
                && source.name === chosen.name
                && source.summary === chosen.summary
                && source.resolution === chosen.resolution
                && source.size_label === chosen.size_label,
            );
        }
        if (!match) throw new Error('Selected source is no longer available. Choose a source again.');
        return match;
    }
    const api = {loadSources, reloadRow, queueSelected, refreshedChoice};
    if (typeof module !== 'undefined' && module.exports) module.exports = api;
    else root.SeasonQueue = api;
})(typeof window !== 'undefined' ? window : globalThis);
