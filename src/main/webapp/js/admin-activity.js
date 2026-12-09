'use strict';

(async () => {
    const { id, el, json, message } = Cookbook;
    const state = id('activityState');
    const dateTimeFormat = new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' });

    function activityRow(event) {
        const row = el('tr');
        const action = (event.action || '').toLowerCase().replaceAll('_', ' ').replace(/^./, letter => letter.toUpperCase());
        const timestamp = Date.parse(event.timestamp);
        const fields = [
            ['When', Number.isFinite(timestamp) ? dateTimeFormat.format(timestamp) : ''],
            ['Action', action],
            ['Actor ID', event.userId],
            ['Details', event.details]
        ];
        for (const [label, value] of fields) {
            const cell = el('td', '', value || '—');
            cell.dataset.label = label;
            row.append(cell);
        }
        return row;
    }

    try {
        const { activities } = await json('/admin/api/activity');
        id('activityBody').replaceChildren(...activities.map(activityRow));
        id('activityTable').hidden = activities.length === 0;
        message(state, activities.length ? '' : 'There is no recent activity.');
    } catch (failure) {
        message(state, '');
        message(id('activityError'), failure.message);
    }
})();
