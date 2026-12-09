'use strict';

(() => {
    const { id, message, post } = Cookbook;
    id('profileForm').addEventListener('submit', async event => {
        event.preventDefault();
        const field = id('name');
        const name = field.value.trim();
        const save = id('saveProfile');
        message(id('errorAlert'), '');
        message(id('successAlert'), '');
        if (!name) {
            message(id('errorAlert'), 'Enter a display name.');
            field.focus();
            return;
        }
        save.disabled = true;
        try {
            await post('/profile', { name });
            message(id('successAlert'), 'Profile updated');
            setTimeout(() => { location.reload(); }, 1200);
        } catch (failure) {
            message(id('errorAlert'), 'Profile could not be updated. ' + failure.message);
            save.disabled = false;
        }
    });
})();
