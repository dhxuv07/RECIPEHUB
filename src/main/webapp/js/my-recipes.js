'use strict';

(() => {
    const { id, el, link, recipeUrl, num, date, status, message, json, recipeCounts, recipeRemoval } = Cookbook;
    const tbody = id('recipesBody');
    const confirm = recipeRemoval(async () => {
        await load();
        id('main').focus();
    });

    function cell(label, value, className) {
        const td = el('td', className);
        td.dataset.label = label;
        td.append(value);
        return td;
    }

    function row(recipe) {
        const tr = el('tr');
        const actions = el('div', 'actions');
        const view = link(recipeUrl('recipe-details', recipe.id), 'View', 'button button-subtle');
        const edit = link(recipeUrl('recipe-form', recipe.id), 'Edit', 'button button-subtle');
        const remove = el('button', 'button button-text', 'Delete');
        remove.type = 'button';
        remove.setAttribute('aria-label', 'Delete ' + (recipe.title || 'recipe'));
        remove.addEventListener('click', () => confirm(recipe));
        actions.append(view, edit, remove);
        tr.append(
            cell('Recipe', el('strong', '', recipe.title || 'Untitled recipe'), 'title-cell'),
            cell('Category', recipe.category || '—'),
            cell('Status', status(recipe.status)),
            cell('Added', date(recipe.createdAt) || '—'),
            cell('Rating', num(recipe.averageRating)),
            cell('Comments', num(recipe.commentCount)),
            cell('Actions', actions)
        );
        return tr;
    }

    async function load() {
        id('loadingSpinner').hidden = false;
        id('recipesContainer').hidden = true;
        id('noRecipes').hidden = true;
        message(id('listError'), '');
        try {
            const { recipes } = await json('/recipe/my-recipes');
            if (!Array.isArray(recipes)) throw new Error('The recipe list is unavailable');
            const counts = recipeCounts(recipes);
            ['totalCount', 'approvedCount', 'pendingCount', 'rejectedCount'].forEach((key, index) => {
                id(key).textContent = num(counts[index]);
            });
            tbody.replaceChildren(...recipes.map(row));
            id('recipesContainer').hidden = !recipes.length;
            id('noRecipes').hidden = !!recipes.length;
        } catch (error) {
            message(id('listError'), error.status === 401 ? 'Sign in to see your recipes.' : 'Your recipes could not be loaded. Try again in a moment.');
        } finally {
            id('loadingSpinner').hidden = true;
        }
    }
    load();
})();
