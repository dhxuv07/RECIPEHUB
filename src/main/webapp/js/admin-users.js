'use strict';

(() => {
    const { id, el, json, message, post } = Cookbook;
    const body = id('usersBody');
    const currentUser = id('main').dataset.user;
    const state = id('usersState');
    const notice = id('usersNotice');
    const error = id('usersError');
    const actions = {
        promote: ['Promote to admin', 'promoted to administrator'],
        activate: ['Activate', 'activated'],
        deactivate: ['Deactivate', 'deactivated']
    };

    function cell(label, text, className) {
        const column = el('td', className, text);
        column.dataset.label = label;
        return column;
    }

    function userRow(user) {
        const row = el('tr');
        const account = cell('Account', null, 'title-cell');
        account.tabIndex = -1;
        account.append(el('strong', '', user.name), el('div', 'muted', user.email));
        const status = cell('Status');
        status.append(el('span', user.active ? 'status status-approved' : 'status status-rejected',
            user.active ? 'Active' : 'Inactive'));
        const controls = cell('Actions');
        if (user.id === currentUser) {
            controls.textContent = 'Current account';
        } else {
            const buttons = el('div', 'actions');
            if (user.role === 'USER') buttons.append(actionButton(row, user, 'promote'));
            buttons.append(actionButton(row, user, user.active ? 'deactivate' : 'activate'));
            controls.append(buttons);
        }
        row.append(account, cell('Role', user.role === 'ADMIN' ? 'Administrator' : 'User'), status, controls);
        return row;
    }

    function actionButton(row, user, action) {
        const button = el('button', 'button button-subtle', actions[action][0]);
        button.type = 'button';
        button.setAttribute('aria-label', actions[action][0] + ' ' + user.email);
        button.addEventListener('click', () => update(row, user, action, button));
        return button;
    }

    async function update(row, user, action, button) {
        const buttons = body.querySelectorAll('button');
        for (const control of buttons) control.disabled = true;
        message(notice, '');
        message(error, '');
        try {
            const result = await post('/admin/api/users/' + encodeURIComponent(user.id) + '/' + action, {});
            const updated = userRow(result.user);
            row.replaceWith(updated);
            updated.firstElementChild.focus();
            message(notice, result.user.email + ' was ' + actions[action][1] + '.');
        } catch (failure) {
            message(error, 'Could not update ' + user.email + '. ' + failure.message);
        } finally {
            for (const control of buttons) control.disabled = false;
            if (button.isConnected) button.focus();
        }
    }

    async function load() {
        try {
            const { users } = await json('/admin/api/users');
            body.replaceChildren(...users.map(userRow));
            id('usersTable').hidden = users.length === 0;
            message(state, users.length ? '' : 'There are no accounts to display.');
        } catch (failure) {
            message(state, '');
            message(error, failure.message);
        }
    }

    load();
})();
