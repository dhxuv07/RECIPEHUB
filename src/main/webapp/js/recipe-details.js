'use strict';

(() => {
    const { id, route, recipeUrl, recipeApi, el, link, message, json, post, recipeImage, date, num, status, recipeRemoval } = Cookbook;
    const recipeId = new URLSearchParams(location.search).get('id');
    const currentUser = id('main').dataset.user;
    const ratingEndpoint = '/rating/' + encodeURIComponent(recipeId);
    const commentEndpoint = '/comment/recipe/' + encodeURIComponent(recipeId);

    function showError(error) {
        id('recipeError').hidden = false;
        id('errorTitle').textContent = error.status === 404 ? 'Recipe not found' : 'Recipe unavailable';
        message(id('errorMessage'), error.message);
        id('recipeSignIn').hidden = error.status !== 401;
    }

    function showList(name, values, empty) {
        id(name).replaceChildren(...(values?.length ? values : [empty]).map(value => el('li', '', value)));
    }

    function displayRecipe(recipe) {
        document.title = (recipe.title || 'Recipe') + ' · Recipe Sharing Platform';
        message(id('categoryBadge'), recipe.category);
        id('recipeTitle').textContent = recipe.title || 'Untitled recipe';
        message(id('recipeDescription'), recipe.description);
        const notes = [];
        if (recipe.authorName) notes.push('By ' + recipe.authorName);
        if (recipe.createdAt && date(recipe.createdAt)) notes.push(date(recipe.createdAt));
        if (recipe.prepTime) notes.push(recipe.prepTime + ' min');
        if (recipe.servings) notes.push(recipe.servings + ' servings');
        if (recipe.difficulty) notes.push(recipe.difficulty);
        message(id('recipeNotes'), notes.join(' · '));
        if (recipe.status === 'PENDING' || recipe.status === 'REJECTED') {
            id('statusInfo').append(status(recipe.status));
            id('statusInfo').hidden = false;
        }
        recipeImage(id('imageContainer'), recipe.imageUrl, recipe.title);
        showList('ingredientsList', recipe.ingredients, 'No ingredients provided');
        showList('instructionsList', recipe.instructions, 'No steps provided');
        if (currentUser && currentUser === recipe.authorId) {
            const remove = el('button', 'button button-text', 'Delete');
            remove.type = 'button';
            const confirm = recipeRemoval(() => { location.href = route('/my-recipes.jsp'); });
            remove.addEventListener('click', () => confirm(recipe));
            const actions = id('editDeleteButtons');
            actions.append(link(recipeUrl('recipe-form', recipe.id), 'Edit recipe', 'button button-subtle'), remove);
            actions.hidden = false;
        }
        id('recipeContent').hidden = false;
    }

    async function loadRatings() {
        const summary = id('ratingSummary');
        try {
            const { averageRating, ratingCount } = await json(ratingEndpoint);
            message(summary, ratingCount > 0
                ? num(averageRating) + ' out of 5 · ' + num(ratingCount) + (ratingCount === 1 ? ' rating' : ' ratings')
                : 'No ratings yet');
        } catch {
            message(summary, 'Ratings are unavailable');
        }
    }

    async function loadComments() {
        const state = id('commentsState');
        const list = id('commentsList');
        try {
            const { comments } = await json(commentEndpoint);
            if (!Array.isArray(comments)) throw new Error('No comment list');
            list.replaceChildren(...comments.map(comment => {
                const row = el('li');
                const when = date(comment.createdAt);
                if (comment.authorName || when) row.append(el('small', '', [comment.authorName, when].filter(Boolean).join(' · ')));
                row.append(el('p', '', comment.content));
                return row;
            }));
            message(state, comments.length ? '' : 'No cooking notes yet');
        } catch {
            message(state, 'Cooking notes are unavailable');
        }
    }

    const ratingForm = id('ratingForm');
    ratingForm?.addEventListener('submit', async event => {
        event.preventDefault();
        const button = id('submitRatingBtn');
        const feedback = id('ratingFeedback');
        const score = Number(new FormData(ratingForm).get('score'));
        button.disabled = true;
        message(feedback, 'Saving rating…');
        try {
            await post('/rating/', { recipeId, score });
            ratingForm.reset();
            message(feedback, 'Rating saved');
            loadRatings();
        } catch (error) {
            message(feedback, 'Rating could not be saved. ' + error.message);
        } finally {
            button.disabled = false;
        }
    });

    id('commentForm')?.addEventListener('submit', async event => {
        event.preventDefault();
        const field = id('commentText');
        const text = field.value.trim();
        const button = id('submitCommentBtn');
        const feedback = id('commentFeedback');
        if (!text) {
            message(feedback, 'Enter a cooking note before posting');
            field.focus();
            return;
        }
        button.disabled = true;
        message(feedback, 'Posting comment…');
        try {
            await post('/comment/', { recipeId, content: text });
            field.value = '';
            message(feedback, 'Comment posted');
            loadComments();
        } catch (error) {
            message(feedback, 'Comment could not be posted. ' + error.message);
        } finally {
            button.disabled = false;
        }
    });

    async function load() {
        if (!recipeId) {
            showError(new Error('Choose a recipe from Discover to open it.'));
            return;
        }
        id('loadingSpinner').hidden = false;
        try {
            const { recipe } = await json(recipeApi(recipeId));
            displayRecipe(recipe);
            loadRatings();
            loadComments();
        } catch (error) {
            const wording = error.status === 401 ? 'Sign in to view this recipe.'
                : error.status === 404 ? 'This recipe may have been removed.' : error.message;
            showError(Object.assign(new Error(wording), { status: error.status }));
        } finally {
            id('loadingSpinner').hidden = true;
        }
    }
    load();
})();
