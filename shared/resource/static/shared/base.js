document.addEventListener('click', event => {
    if (event.target.closest('.menu')) {
        return
    }

    document.querySelectorAll('.menu[open]').forEach(closeMenu)
})

// Also reset submenus when the native details trigger closes the menu.
document.addEventListener('toggle', event => {
    if (event.target.matches('.menu') && !event.target.open) {
        closeMenu(event.target)
    }
}, true)

function closeMenu(element) {
    const menu = element.closest('.menu')
    if (!menu) return

    menu.querySelectorAll('.menu-submenu[open]').forEach(submenu => {
        submenu.removeAttribute('open')
    })
    menu.removeAttribute('open')
}
