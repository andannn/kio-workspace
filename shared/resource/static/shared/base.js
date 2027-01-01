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

function createSlashCommandMenu({ selector, onExecute, menuId = 'slash-command-menu' }) {
    let activeInput = null
    let activePos = 0

    const getMenu = () => document.getElementById(menuId)
    const getVisibleItems = menu => Array.from(menu.querySelectorAll('.slash-command-item:not([hidden])'))

    function positionMenu(menu, input) {
        const rect = input.getBoundingClientRect()
        const menuHeight = Math.min(menu.scrollHeight || 280, 280)
        const showAbove = window.innerHeight - rect.bottom < menuHeight + 12 && rect.top > menuHeight + 12
        menu.style.top = `${showAbove ? Math.max(8, rect.top - menuHeight - 6) : Math.min(window.innerHeight - menuHeight - 8, rect.bottom + 6)}px`
        menu.style.left = `${Math.max(8, Math.min(rect.left, window.innerWidth - 248))}px`
    }

    function updateActive(menu) {
        const activeEl = getVisibleItems(menu)[activePos] ?? null
        menu.querySelectorAll('.slash-command-item').forEach(el => {
            const isActive = el === activeEl
            el.classList.toggle('is-active', isActive)
            el.setAttribute('aria-selected', String(isActive))
        })
        activeEl?.scrollIntoView({ block: 'nearest' })
    }

    function close() {
        const menu = getMenu()
        if (menu?.matches(':popover-open')) {
            menu.hidePopover()
        }
        activeInput = null
        activePos = 0
    }

    function open(input) {
        const menu = getMenu()
        if (!menu) return

        if (menu.dataset.slashBound !== 'true') {
            menu.dataset.slashBound = 'true'
            menu.addEventListener('mousedown', event => {
                const itemEl = event.target.closest('.slash-command-item')
                if (!itemEl) return
                event.preventDefault()
                const commandId = itemEl.dataset.commandId
                const targetInput = activeInput
                close()
                if (commandId && targetInput) onExecute(commandId, targetInput)
            })
        }

        const q = input.value.slice(1).trim().toLowerCase()
        let visibleCount = 0
        menu.querySelectorAll('.slash-command-item').forEach(el => {
            const text = `${el.dataset.label || ''} ${el.dataset.hint || ''} ${el.dataset.keywords || ''}`.toLowerCase()
            const visible = !q || text.includes(q)
            el.hidden = !visible
            if (visible) visibleCount += 1
        })

        const emptyEl = menu.querySelector('.slash-command-empty')
        if (emptyEl) emptyEl.hidden = visibleCount > 0

        if (activeInput !== input || activePos >= visibleCount) activePos = 0
        activeInput = input

        if (!menu.matches(':popover-open')) menu.showPopover()
        updateActive(menu)
        positionMenu(menu, input)
    }

    function handleKeyDown(event, input) {
        const menu = getMenu()
        if (activeInput !== input || !menu?.matches(':popover-open')) return false

        if (event.key === 'Escape') {
            event.preventDefault()
            close()
            return true
        }

        const visibleEls = getVisibleItems(menu)
        if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
            event.preventDefault()
            if (visibleEls.length > 0) {
                const delta = event.key === 'ArrowDown' ? 1 : -1
                activePos = (activePos + delta + visibleEls.length) % visibleEls.length
                updateActive(menu)
            }
            return true
        }

        if (event.key === 'Enter' && !event.shiftKey) {
            event.preventDefault()
            const commandId = visibleEls[activePos]?.dataset.commandId
            close()
            if (commandId) onExecute(commandId, input)
            return true
        }

        return false
    }

    const syncFromInput = event => {
        if (event.isComposing) return
        const target = event.target
        if (!(target instanceof HTMLElement) || !target.matches(selector)) return
        if (target.value.startsWith('/') && !target.value.includes('\n')) {
            open(target)
        } else if (activeInput === target) {
            close()
        }
    }

    const reposition = () => {
        const menu = getMenu()
        if (activeInput && menu?.matches(':popover-open')) positionMenu(menu, activeInput)
    }

    document.addEventListener('input', syncFromInput)
    document.addEventListener('compositionend', syncFromInput)
    document.addEventListener('mousedown', event => {
        if (!activeInput) return
        const menu = getMenu()
        if (menu?.contains(event.target) || event.target === activeInput) return
        close()
    })
    document.addEventListener('focusout', event => {
        if (event.target === activeInput) {
            setTimeout(() => { if (document.activeElement !== activeInput) close() }, 0)
        }
    })
    window.addEventListener('resize', reposition)
    document.addEventListener('scroll', reposition, true)

    return { handleKeyDown, close }
}
