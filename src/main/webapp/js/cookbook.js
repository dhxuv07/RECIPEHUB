'use strict';

const Cookbook = (() => {
    const id = name => document.getElementById(name);
    const path = document.body.dataset.context;
    const route = suffix => path + suffix;
    const numberFormat = new Intl.NumberFormat();
    const dateFormat = new Intl.DateTimeFormat(undefined, { dateStyle: 'medium' });
    const num = value => Number.isFinite(value) ? numberFormat.format(value) : '—';
    const date = value => value && !Number.isNaN(Date.parse(value)) ? dateFormat.format(new Date(value)) : '';
    const recipeUrl = (page, recipeId) => route('/' + page + '.jsp?id=' + encodeURIComponent(recipeId));
    const recipeApi = recipeId => '/recipe/' + encodeURIComponent(recipeId);
    const statusLabels = { APPROVED: 'Approved', PENDING: 'Pending review', REJECTED: 'Rejected' };

    function el(tag, className, value) {
        const node = document.createElement(tag);
        if (className) node.className = className;
        if (value != null) node.textContent = value;
        return node;
    }

    function link(href, label, className) {
        const node = el('a', className, label);
        node.href = href;
        return node;
    }

    function message(node, text) {
        node.textContent = text || '';
        node.hidden = !text;
    }

    function status(value) {
        const label = Object.hasOwn(statusLabels, value) ? statusLabels[value] : 'Unknown';
        return el('span', 'status ' + (label === 'Unknown' ? '' : 'status-' + value.toLowerCase()), label);
    }

    function recipeImage(container, source, description) {
        if (!source) return;
        let url;
        try {
            url = new URL(source, location.href);
        } catch {
            return;
        }
        if (!['http:', 'https:'].includes(url.protocol)) return;
        const image = el('img');
        image.alt = description || '';
        image.decoding = 'async';
        image.loading = 'lazy';
        image.addEventListener('error', () => image.remove(), { once: true });
        image.src = url.href;
        container.append(image);
    }

    async function json(endpoint, options = {}) {
        const response = await fetch(route(endpoint), {
            ...options,
            headers: { Accept: 'application/json', ...options.headers }
        });
        if (response.status === 401) throw Object.assign(new Error('Sign in to continue'), { status: 401 });
        const data = await response.json().catch(() => null);
        if (!response.ok || data?.success !== true) {
            throw Object.assign(new Error(data?.error || 'The request could not be completed'), { status: response.status });
        }
        return data;
    }

    const post = (endpoint, payload) => json(endpoint, {
        method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload)
    });

    function recipeCounts(recipes) {
        return [recipes.length, ...['APPROVED', 'PENDING', 'REJECTED'].map(value =>
            recipes.filter(recipe => recipe.status === value).length)];
    }

    function recipeRemoval(onDeleted) {
        const dialog = id('deleteModal');
        const confirm = id('confirmDeleteBtn');
        const feedback = id('deleteError');
        let selectedRecipe;
        let deleting = false;
        dialog.addEventListener('cancel', event => {
            if (deleting) event.preventDefault();
        });
        confirm.addEventListener('click', async () => {
            if (deleting || !selectedRecipe) return;
            deleting = true;
            confirm.disabled = true;
            id('cancelDeleteBtn').disabled = true;
            message(feedback, '');
            try {
                await json(recipeApi(selectedRecipe.id) + '/delete', { method: 'POST', body: new FormData() });
                dialog.close();
                await onDeleted();
            } catch (error) {
                message(feedback, 'The recipe could not be deleted. ' + error.message);
            } finally {
                deleting = false;
                confirm.disabled = false;
                id('cancelDeleteBtn').disabled = false;
            }
        });
        return recipe => {
            selectedRecipe = recipe;
            id('deleteTitle').textContent = 'Delete ' + (recipe.title || 'this recipe') + '?';
            message(feedback, '');
            dialog.showModal();
        };
    }

    const menu = id('menuToggle');
    const links = id('siteLinks');
    menu.addEventListener('click', () => {
        const expanded = menu.getAttribute('aria-expanded') === 'true';
        menu.setAttribute('aria-expanded', String(!expanded));
        links.toggleAttribute('data-open', !expanded);
    });
    links.parentElement.addEventListener('keydown', event => {
        if (event.key === 'Escape' && links.hasAttribute('data-open')) {
            menu.click();
            menu.focus();
        }
    });
    for (const link of links.querySelectorAll('a')) {
        if (new URL(link.href).pathname === location.pathname) link.setAttribute('aria-current', 'page');
    }

    const back = id('goBack');
    if (back && history.length > 1) {
        back.hidden = false;
        back.addEventListener('click', () => history.back());
    }

    return { id, route, num, date, recipeUrl, recipeApi, el, link, message, status, recipeImage, json, post, recipeCounts, recipeRemoval };
})();
