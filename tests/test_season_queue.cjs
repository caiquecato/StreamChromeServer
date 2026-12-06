const assert = require('node:assert/strict');
const {loadSources, reloadRow, queueSelected, refreshedChoice} = require('../assets/season_queue.js');
(async () => {
    assert.equal(refreshedChoice({source_key:'exact'}, [{source_key:'different',playable:true}, {source_key:'exact',playable:true,stream_token:'fresh'}]).stream_token, 'fresh');
    assert.equal(
        refreshedChoice(
            {source_key:'old-url-sig', filename:'Show.S01E01.2160p.mkv', addon:'AIO', size_bytes:5000, playable:true},
            [{source_key:'new-url-sig', filename:'Show.S01E01.2160p.mkv', addon:'AIO', size_bytes:5000, playable:true, stream_token:'rotated'}],
        ).stream_token,
        'rotated',
    );
    assert.equal(
        refreshedChoice(
            {source_key:'old', addon:'AIO', name:'[TB] 4K', summary:'PT Dual', resolution:'4K', size_label:'5 GB', playable:true},
            [{source_key:'new', addon:'AIO', name:'[TB] 4K', summary:'PT Dual', resolution:'4K', size_label:'5 GB', playable:true, stream_token:'by-meta'}],
        ).stream_token,
        'by-meta',
    );
    assert.throws(() => refreshedChoice({source_key:'gone'}, [{source_key:'different',playable:true}]), /no longer available/);

    const rows = Array.from({length: 7}, (_, i) => ({ep: {id: String(i)}, selected: true}));
    let running = 0, peak = 0;
    await loadSources(rows, async id => {
        peak = Math.max(peak, ++running);
        await new Promise(resolve => setTimeout(resolve, 2));
        running--;
        if (id === '2') throw Error('Unavailable');
        return [{stream_token: id, playable: true}, {playable: false}];
    }, () => {}, () => true);
    assert.equal(peak, 3);
    assert.equal(rows[2].error, 'Unavailable');
    assert.equal(rows[0].streams.length, 1);
    assert.equal(rows[0].choice, '', 'Never silently choose a source');

    // Reload a failed episode row individually and recover its sources
    await reloadRow(rows[2], async id => [{stream_token: `${id}-reloaded`, filename: 'ep2.mkv', playable: true}], () => {}, () => true);
    assert.equal(rows[2].error, '');
    assert.equal(rows[2].streams.length, 1);
    assert.equal(rows[2].streams[0].stream_token, '2-reloaded');

    // Reload an already-selected episode row and preserve matching choice across rotated tokens
    rows[0].streams = [{stream_token: 'old-0', source_key: 'k0', filename: 'ep0.mkv', size_bytes: 123, playable: true}];
    rows[0].choice = 'old-0';
    await reloadRow(rows[0], async () => [{stream_token: 'new-0', source_key: 'k0-rot', filename: 'ep0.mkv', size_bytes: 123, playable: true}], () => {}, () => true);
    assert.equal(rows[0].choice, 'new-0');

    for (const row of rows) row.choice = row.streams?.[0]?.stream_token ?? '';
    rows[1].selected = false;
    const sent = [];
    await queueSelected(rows, async (stream, ep) => {
        if (ep.id === '4') throw Error('Failed');
        sent.push(stream.stream_token);
    }, () => {});
    assert.deepEqual(sent, ['new-0', '2-reloaded', '3', '5', '6']);
    assert.equal(rows[4].queueError, 'Failed');
    assert.equal(rows[0].queued, true);
    await queueSelected(rows, async (stream) => sent.push(stream.stream_token), () => {});
    assert.deepEqual(sent, ['new-0', '2-reloaded', '3', '5', '6', '4'], 'Retry only failed rows');
    console.log('Season sources: bounded loading, per-episode reload, rotated-token matching, explicit choices, skipped episodes, partial failure and retry passed.');
})().catch(err => { console.error(err); process.exitCode = 1; });
