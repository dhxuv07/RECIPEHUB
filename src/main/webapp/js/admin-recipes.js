'use strict';

(() => {
    const { id, el, link, recipeUrl, status, message, json, post } = Cookbook;
    const list = id('reviewRecipes');
    const state = id('reviewState');
    const error = id('reviewError');

    function recipeRow(recipe) {
        const row = el('li', 'panel stack');
        const title = link(recipeUrl('recipe-details', recipe.id), recipe.title);
        const badge = status(recipe.status);
        row.append(title, badge);

        if (recipe.status === 'PENDING') {
            const actions = el('div', 'actions');
            for (const [action, label] of [['approve', 'Approve'], ['reject', 'Reject']]) {
                const button = el('button', 'button button-subtle', label);
                button.type = 'button';
                button.setAttribute('aria-label', label + ' ' + recipe.title);
                button.addEventListener('click', () => moderate(recipe, action, actions, badge, title));
                actions.append(button);
            }
            row.append(actions);
        }
        return row;
    }

    async function moderate(recipe, action, actions, badge, title) {
        for (const button of actions.children) button.disabled = true;
        message(error, '');
        try {
            const result = await post('/admin/api/recipes/' + encodeURIComponent(recipe.id) + '/' + action, {});
            badge.replaceWith(status(action === 'approve' ? 'APPROVED' : 'REJECTED'));
            actions.remove();
            message(state, result.message + '.');
            title.focus();
        } catch (failure) {
            message(error, failure.message);
            for (const button of actions.children) button.disabled = false;
        }
    }

    async function load() {
        try {
            const { recipes } = await json('/admin/api/recipes');
            list.replaceChildren(...recipes.map(recipeRow));
            message(state, recipes.length ? '' : 'There are no recipes to review.');
        } catch (failure) {
            message(state, '');
            message(error, failure.message);
        }
    }

    load();
})();
