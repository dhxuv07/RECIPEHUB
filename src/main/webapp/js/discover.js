'use strict';

(() => {
    const { id, num, el, link, recipeUrl, recipeImage, message, json } = Cookbook;
    const container = id('recipesContainer');
    const searchInput = id('searchInput');
    const categoryFilter = id('categoryFilter');
    const states = ['loadingSpinner', 'signInState', 'searchError', 'noRecipes'];
    let pending;

    function showState(state) {
        for (const name of states) id(name).hidden = name !== state;
    }

    function renderCard(recipe) {
        const card = el('article', 'recipe-card');
        const photo = el('div', 'recipe-photo');
        photo.append(el('span', '', 'No recipe photo'));
        recipeImage(photo, recipe.imageUrl, recipe.title);
        const copy = el('div', 'recipe-card-copy');
        const title = el('h2');
        title.append(link(recipeUrl('recipe-details', recipe.id), recipe.title || 'Untitled recipe'));
        if (recipe.category) copy.append(el('p', 'eyebrow', recipe.category));
        copy.append(title);
        if (recipe.description) {
            const description = recipe.description;
            copy.append(el('p', '', description.length > 118 ? description.slice(0, 118).trimEnd() + '…' : description));
        }
        if (typeof recipe.averageRating === 'number' && recipe.ratingCount > 0) {
            copy.append(el('span', 'hint', num(recipe.averageRating) + ' / 5 · ' + num(recipe.ratingCount) + ' ratings'));
        }
        card.append(photo, copy);
        return card;
    }

    async function load() {
        pending?.abort();
        const request = new AbortController();
        pending = request;
        const query = new URLSearchParams();
        const search = searchInput.value.trim();
        if (search) query.set('search', search);
        if (categoryFilter.value) query.set('category', categoryFilter.value);
        showState('loadingSpinner');
        message(id('resultsCount'), '');
        container.replaceChildren();
        try {
            const { recipes } = await json('/recipe/' + (query.size ? '?' + query : ''), { signal: request.signal });
            if (pending !== request) return;
            if (!Array.isArray(recipes)) throw new Error('The recipe list is unavailable');
            showState(recipes.length ? '' : 'noRecipes');
            message(id('resultsCount'), num(recipes.length) + (recipes.length === 1 ? ' recipe' : ' recipes'));
            container.replaceChildren(...recipes.map(renderCard));
        } catch (error) {
            if (pending !== request || error.name === 'AbortError') return;
            showState(error.status === 401 ? 'signInState' : 'searchError');
            message(id('searchErrorText'), 'The recipes could not be loaded. Try again in a moment.');
        }
    }

    id('recipeSearch').addEventListener('submit', event => { event.preventDefault(); load(); });
    categoryFilter.addEventListener('change', load);
    id('retrySearch').addEventListener('click', load);
    id('clearSearch').addEventListener('click', () => {
        searchInput.value = '';
        categoryFilter.value = '';
        searchInput.focus();
        load();
    });
    load();
})();
