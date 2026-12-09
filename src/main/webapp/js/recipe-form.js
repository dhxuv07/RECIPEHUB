'use strict';

(() => {
    const { id, el, route, json, post, recipeApi, message } = Cookbook;
    const form = id('recipeForm');
    const save = id('saveRecipe');
    const error = id('errorAlert');
    const success = id('successAlert');
    const edit = id('main').dataset.edit === 'true';
    const recipeId = new URLSearchParams(location.search).get('id') || '';
    let nextInput = 0;

    function renumber(container, label) {
        Array.from(container.children).forEach((row, index) => {
            const count = index + 1;
            row.querySelector('.line-number').textContent = String(count).padStart(2, '0');
            row.querySelector('label').textContent = label + ' ' + count;
            row.querySelector('button').setAttribute('aria-label', 'Remove ' + label.toLowerCase() + ' ' + count);
        });
    }

    function addRow(container, label, multiline, value = '', focus = false) {
        const number = el('span', 'line-number');
        number.setAttribute('aria-hidden', 'true');
        const field = el('div', 'field');
        const input = el(multiline ? 'textarea' : 'input', 'ingredient-input');
        input.id = 'line-' + ++nextInput;
        input.maxLength = multiline ? 500 : 200;
        if (multiline) input.rows = 2;
        input.value = value;
        const fieldLabel = el('label');
        fieldLabel.htmlFor = input.id;
        field.append(fieldLabel, input);
        const remove = el('button', 'button button-text', 'Remove');
        remove.type = 'button';
        const row = el('div', 'line-item');
        row.append(number, field, remove);
        container.append(row);
        const add = id(multiline ? 'addInstruction' : 'addIngredient');
        remove.addEventListener('click', () => {
            const neighbor = row.nextElementSibling || row.previousElementSibling;
            row.remove();
            renumber(container, label);
            (neighbor?.querySelector('.ingredient-input') || add).focus();
        });
        renumber(container, label);
        if (focus) input.focus();
    }

    const ingredients = id('ingredientsList');
    const steps = id('instructionsList');
    id('addIngredient').addEventListener('click', () => addRow(ingredients, 'Ingredient', false, '', true));
    id('addInstruction').addEventListener('click', () => addRow(steps, 'Step', true, '', true));

    async function load() {
        if (!edit) {
            addRow(ingredients, 'Ingredient', false);
            addRow(steps, 'Step', true);
            return;
        }
        save.disabled = true;
        id('loadingRecipe').hidden = false;
        try {
            const { recipe } = await json(recipeApi(recipeId));
            for (const name of ['title', 'description', 'imageUrl']) id(name).value = recipe[name] || '';
            const category = id('category');
            if (recipe.category && !Array.from(category.options).some(option => option.value === recipe.category)) {
                category.add(new Option(recipe.category, recipe.category));
            }
            category.value = recipe.category || '';
            for (const value of recipe.ingredients?.length ? recipe.ingredients : ['']) addRow(ingredients, 'Ingredient', false, value);
            for (const value of recipe.instructions?.length ? recipe.instructions : ['']) addRow(steps, 'Step', true, value);
            save.disabled = false;
        } catch (failure) {
            message(error, 'Recipe details could not be loaded. ' + failure.message);
        } finally {
            id('loadingRecipe').hidden = true;
        }
    }

    form.addEventListener('submit', async event => {
        event.preventDefault();
        if (save.disabled) return;
        message(error, '');
        message(success, '');
        const values = container => Array.from(container.querySelectorAll('.ingredient-input'), field => field.value.trim()).filter(Boolean);
        const payload = {
            title: id('title').value.trim(),
            category: id('category').value.trim(),
            description: id('description').value.trim(),
            imageUrl: id('imageUrl').value.trim(),
            ingredients: values(ingredients),
            instructions: values(steps)
        };
        if (!payload.title || !payload.category || !payload.ingredients.length || !payload.instructions.length) {
            const target = !payload.title ? id('title') : !payload.category ? id('category') : !payload.ingredients.length
                ? ingredients.querySelector('input') || id('addIngredient') : steps.querySelector('textarea') || id('addInstruction');
            message(error, 'Provide a title, category, at least one ingredient, and at least one step.');
            target.focus();
            return;
        }
        save.disabled = true;
        try {
            await post(edit ? recipeApi(recipeId) + '/update' : '/recipe/create', payload);
            message(success, 'Recipe saved. Opening your recipe collection…');
            setTimeout(() => { location.href = route('/my-recipes.jsp'); }, 1200);
        } catch (failure) {
            message(error, 'Recipe could not be saved. ' + failure.message);
            save.disabled = false;
        }
    });

    load();
})();
