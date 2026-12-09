'use strict';

(async () => {
    const { id, num, message, json, recipeCounts } = Cookbook;
    const admin = Boolean(id('adminStats'));
    const state = id('statsState');
    if (admin) {
        const [accounts, platform] = await Promise.allSettled([
            json('/admin/api/users/count'), json('/admin/api/statistics')
        ]);
        if (accounts.status === 'fulfilled') id('totalUsers').textContent = num(accounts.value.totalUsers);
        if (platform.status === 'fulfilled') {
            for (const key of ['totalRecipes', 'pendingRecipes', 'totalRatings']) {
                id(key).textContent = num(platform.value.statistics?.[key]);
            }
        }
        const notices = [];
        if (accounts.status === 'rejected') notices.push('User totals are unavailable.');
        if (platform.status === 'rejected') notices.push('Recipe and rating totals are unavailable.');
        message(state, notices.join(' '));
        return;
    }
    try {
        const { recipes } = await json('/recipe/my-recipes');
        if (!Array.isArray(recipes)) throw new Error('The recipe list is unavailable');
        const counts = recipeCounts(recipes);
        ['totalRecipes', 'approvedRecipes', 'pendingRecipes', 'rejectedRecipes'].forEach((key, index) => {
            id(key).textContent = num(counts[index]);
        });
        message(state, '');
    } catch {
        message(state, 'Recipe totals are unavailable');
    }
})();
