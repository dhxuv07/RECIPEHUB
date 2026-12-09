'use strict';

(() => {
    const { id, message, route, post } = Cookbook;
    const registerForm = id('registerForm');
    const form = registerForm || id('loginForm');
    const button = registerForm ? id('registerBtn') : id('loginBtn');
    const errorNotice = id('errorAlert');
    const successNotice = id('successAlert');
    const loading = form.querySelector('.loading-spinner');
    const password = id('password');

    if (registerForm) {
        const suggestions = {
            length: /^.{6,}$/,
            uppercase: /[A-Z]/,
            lowercase: /[a-z]/,
            number: /[0-9]/
        };
        password.addEventListener('input', () => {
            for (const [name, pattern] of Object.entries(suggestions)) {
                id('req-' + name).classList.toggle('met', pattern.test(password.value));
            }
        });
        for (const field of [password, id('confirmPassword')]) {
            field.addEventListener('input', () => id('confirmPassword').removeAttribute('aria-invalid'));
        }
    }

    form.addEventListener('submit', async event => {
        event.preventDefault();
        message(errorNotice, '');
        message(successNotice, '');
        if (registerForm && password.value !== id('confirmPassword').value) {
            id('confirmPassword').setAttribute('aria-invalid', 'true');
            message(errorNotice, 'The passwords do not match.');
            id('confirmPassword').focus();
            return;
        }
        const email = id('email').value.trim();
        const name = registerForm ? id('name').value.trim() : '';
        if (!email || (registerForm && !name)) {
            message(errorNotice, 'Please fill in each field.');
            (email ? id('name') : id('email')).focus();
            return;
        }

        button.disabled = true;
        loading.hidden = false;
        try {
            const details = registerForm ? { name, email, password: password.value } : { email, password: password.value };
            const { redirect } = await post(registerForm ? '/auth/register' : '/auth/login', details);
            message(successNotice, registerForm ? 'Account created' : 'Signed in');
            location.href = route(redirect);
        } catch (failure) {
            message(successNotice, '');
            const detail = failure.status === 401 ? 'Email or password is incorrect' : failure.message;
            message(errorNotice, detail || 'The request could not be completed. Try again.');
            button.disabled = false;
        } finally {
            loading.hidden = true;
        }
    });
})();
