function handleAfterSwap() {
    highlightCodeBlocks()
    updateOrderedListNumbers()
}

document.addEventListener('htmx:afterSwap', handleAfterSwap)
document.addEventListener('htmx:oobAfterSwap', handleAfterSwap)

function getBlockContainer(element) {
    return element.closest('.note-block')
}

function getBlockInput(block) {
    if (!block) {
        return null
    }

    return block.querySelector(
        '.text-block, .image-block-content, .code-block, .hr-block, .table-block'
    )
}

function focusInput(input, cursorPosition = null) {
    if (!input) {
        return false
    }

    input.focus()

    if (!(input instanceof HTMLTextAreaElement)) {
        return true
    }

    if (cursorPosition === 'start') {
        input.selectionStart = 0
        input.selectionEnd = 0
    } else if (cursorPosition === 'end') {
        const end = input.value.length

        input.selectionStart = end
        input.selectionEnd = end
    }

    return true
}

function focusBlock(block, cursorPosition = null) {
    const input = getBlockInput(block)
    if (!input) return false

    if (input.classList.contains('code-block') && cursorPosition === 'edit') {
        editCodeBlock(input)
        return true
    }

    if (input.classList.contains('table-block')) {
        if (cursorPosition === 'edit' || cursorPosition === 'start') {
            return focusInput(input.querySelector('.table-cell-input') ?? input, 'start')
        }
        if (cursorPosition === 'end') {
            const cells = input.querySelectorAll('.table-cell-input')
            return focusInput(cells[cells.length - 1] ?? input, 'end')
        }
    }

    return focusInput(input, cursorPosition)
}

function focusPreviousBlock(element) {
    const currentBlock = getBlockContainer(element)

    if (!currentBlock) {
        return false
    }

    if (currentBlock.previousElementSibling) {
        return focusBlock(
            currentBlock.previousElementSibling,
            'end'
        )
    }

    const titleInput = currentBlock.closest('.note-document')?.querySelector('.note-title')
    return focusInput(titleInput, 'end')
}

function focusNextBlock(element) {
    const currentBlock = getBlockContainer(element)

    if (!currentBlock) {
        return
    }

    focusBlock(
        currentBlock.nextElementSibling,
        'start'
    )
}

function addTextBlockAfter(element, noteId, blockId, type = 'text', indent = 0) {
    const currentBlock = getBlockContainer(element)

    if (!currentBlock) {
        return
    }

    const anchorId = currentBlock.id
    const query = indent > 0 ? `type=${type}&indent=${indent}` : `type=${type}`
    return htmx.ajax(
        'POST',
        `/notes/${noteId}/blocks/${blockId}/after?${query}`,
        {
            target: `#${anchorId}`,
            swap: 'afterend'
        }
    ).then(() => focusBlock(document.getElementById(anchorId)?.nextElementSibling, 'start'))
}

function deleteBlock(element, noteId, blockId) {
    const currentBlock = getBlockContainer(element)

    if (!currentBlock) {
        return
    }

    const hadFocus = currentBlock.contains(document.activeElement) || document.activeElement === document.body
    const previousBlock = currentBlock.previousElementSibling
    const nextBlock = currentBlock.nextElementSibling
    const titleInput = currentBlock.closest('.note-document')?.querySelector('.note-title')

    return htmx.ajax(
        'DELETE',
        `/notes/${noteId}/blocks/${blockId}`,
        {
            target: `#${currentBlock.id}`,
            swap: 'delete'
        }
    ).then(() => {
        if (hadFocus) {
            if (previousBlock) {
                focusBlock(previousBlock, 'end')
            } else if (nextBlock) {
                focusBlock(nextBlock, 'start')
            } else {
                focusInput(titleInput, 'end')
            }
        }
        updateOrderedListNumbers()
    })
}

function handleTitleKeyDown(event, input) {
    if (event.isComposing) return

    if (event.key === 'Enter') {
        event.preventDefault()

        if (event.shiftKey) return

        const noteId = input.dataset.noteId
        const containerId = `note-blocks-${noteId}`

        htmx.ajax(
            "POST",
            `/notes/${noteId}/blocks?type=text`,
            {
                target: `#${containerId}`,
                swap: 'afterbegin',
            }
        ).then(() => focusBlock(document.getElementById(containerId)?.querySelector('.note-block'), 'start'))
        return
    }

    if (event.key === 'ArrowDown' && input.selectionStart === input.value.length) {
        const firstBlock = input.closest('.note-document')?.querySelector('.note-blocks .note-block')
        if (firstBlock) {
            event.preventDefault()
            focusBlock(firstBlock, 'start')
        }
    }
}

function handleTextBlockKeyDown(event, input) {
    if (event.isComposing) return
    if (event.target.classList.contains('table-cell-input')) return

    if (noteSlashCommand.handleKeyDown(event, input)) {
        return
    }

    if (input.classList.contains('code-block')) {
        handleCodeBlockKeyDown(event, input)
        return
    }

    if (
        input.classList.contains('image-block-content') ||
        input.classList.contains('hr-block') ||
        input.classList.contains('table-block')
    ) {
        handleNonTextBlockKeyDown(event, input)
        return
    }

    if (event.key === 'Enter' && event.shiftKey) return

    if (input.classList.contains('bullet-list-text')) {
        handleListKeyDown(event, input, 'bullet_list_item')
        return
    }

    if (input.classList.contains('ordered-list-text')) {
        handleListKeyDown(event, input, 'ordered_list_item')
        return
    }

    if (input.classList.contains('task-list-text')) {
        handleTaskListKeyDown(event, input)
        return
    }

    handleCommonTextKeyDown(event, input)
}

function handleListKeyDown(event, input, listType) {
    if (event.key === 'Tab') {
        event.preventDefault()
        updateListIndent(input, event.shiftKey ? -1 : 1)
        return
    }

    if (
        event.key === 'Backspace' &&
        input.selectionStart === 0 &&
        input.selectionEnd === 0 &&
        getListIndent(input) > 0
    ) {
        event.preventDefault()
        updateListIndent(input, -1)
        return
    }

    if (event.key === 'Enter') {
        event.preventDefault()
        if (input.value === '') {
            if (getListIndent(input) > 0) {
                updateListIndent(input, -1)
            } else {
                convertBlockToPlainText(input)
            }
        } else {
            addTextBlockAfter(
                input,
                input.dataset.noteId,
                input.dataset.blockId,
                listType,
                getListIndent(input)
            )
        }
        return
    }

    handleCommonTextKeyDown(event, input)
}

function handleTaskListKeyDown(event, input) {
    if (event.key === 'Enter') {
        event.preventDefault()
        if (input.value === '') {
            convertBlockToPlainText(input)
        } else {
            addTextBlockAfter(
                input,
                input.dataset.noteId,
                input.dataset.blockId,
                'task_list_item'
            )
        }
        return
    }

    handleCommonTextKeyDown(event, input)
}

function handleCommonTextKeyDown(event, input) {
    const noteId = input.dataset.noteId
    const blockId = input.dataset.blockId
    const currentBlock = getBlockContainer(input)

    if (event.key === 'Backspace' && input.value === '') {
        event.preventDefault()
        deleteBlock(input, noteId, blockId)
        return
    }

    if (event.key === 'Enter') {
        event.preventDefault()
        addTextBlockAfter(input, noteId, blockId)
        return
    }

    if (event.key === 'ArrowUp' && input.selectionStart === 0) {
        if (focusPreviousBlock(input)) {
            event.preventDefault()
        }
        return
    }

    if (event.key === 'ArrowDown' && input.selectionStart === input.value.length) {
        if (currentBlock?.nextElementSibling) {
            event.preventDefault()
            focusNextBlock(input)
        }
    }
}

function convertBlockToPlainText(input) {
    const currentBlock = getBlockContainer(input)
    if (!currentBlock) return

    const blockId = currentBlock.id
    htmx.ajax(
        'POST',
        `/notes/${input.dataset.noteId}/blocks/${input.dataset.blockId}/change-type?type=text`,
        {
            target: `#${blockId}`,
            swap: 'outerHTML',
            values: {
                text: '',
            },
        }
    ).then(() => focusBlock(document.getElementById(blockId), 'start'))
}

function handleCodeBlockKeyDown(event, input) {
    const isEditing = input.classList.contains('is-editing')
    if (isEditing) {
        if (event.key === 'Enter' && !event.shiftKey) {
            event.preventDefault()
            addTextBlockAfter(input, input.dataset.noteId, input.dataset.blockId)
        }
        return
    }

    handleNonTextBlockKeyDown(event, input)
}

function handleNonTextBlockKeyDown(event, input) {
    const noteId = input.dataset.noteId
    const blockId = input.dataset.blockId
    const currentBlock = getBlockContainer(input)

    if (event.key === 'Enter') {
        event.preventDefault()
        addTextBlockAfter(input, noteId, blockId)
    } else if (event.key === 'ArrowUp') {
        if (focusPreviousBlock(input)) {
            event.preventDefault()
        }
    } else if (event.key === 'ArrowDown' && currentBlock?.nextElementSibling) {
        event.preventDefault()
        focusNextBlock(input)
    } else if (event.key === 'Backspace') {
        event.preventDefault()
        deleteBlock(input, noteId, blockId)
    }
}

function getListIndent(input) {
    const item = input.closest('.bullet-list-item, .ordered-list-item')
    return Number.parseInt(item?.dataset.indent ?? '0', 10) || 0
}

function updateListIndent(input, delta) {
    const item = input.closest('.bullet-list-item, .ordered-list-item')
    if (!item) return

    const currentIndent = getListIndent(input)
    const nextIndent = Math.max(0, Math.min(6, currentIndent + delta))
    if (nextIndent === currentIndent) return

    item.dataset.indent = String(nextIndent)
    item.style.setProperty('--indent', String(nextIndent))
    updateOrderedListNumbers()

    const noteId = input.dataset.noteId
    const blockId = input.dataset.blockId

    htmx.ajax(
        'POST',
        `/notes/${noteId}/blocks/${blockId}/indent`,
        {
            swap: 'none',
            values: {
                indent: nextIndent,
            },
        }
    )
}

function updateOrderedListNumbers() {
    document.querySelectorAll('[id^="note-blocks-"]').forEach(container => {
        let counters = {}
        container.querySelectorAll('.note-block').forEach(block => {
            const item = block.querySelector('.ordered-list-item')
            if (!item) {
                counters = {}
                return
            }

            const indent = Number.parseInt(item.dataset.indent ?? '0', 10) || 0
            Object.keys(counters).forEach(key => {
                if (Number(key) > indent) {
                    delete counters[key]
                }
            })
            counters[indent] = (counters[indent] ?? 0) + 1

            const marker = item.querySelector('.ordered-list-marker')
            if (marker) {
                marker.textContent = `${counters[indent]}.`
            }
        })
    })
}

function highlightCodeBlocks() {
    document.querySelectorAll('pre code:not([data-highlighted])')
        .forEach(element => hljs.highlightElement(element));
}

document.addEventListener('DOMContentLoaded', () => {
    highlightCodeBlocks()
    updateOrderedListNumbers()
});

function editCodeBlock(block) {
    if (block.classList.contains('is-editing')) return;
    block.classList.add('is-editing');
    const input = block.querySelector('.code-block-editor');
    input.focus();
}

function previewCodeBlock(input) {
    const block = input.closest('.code-block');
    const code = block.querySelector('pre code');

    // Sync editor content to preview
    code.textContent = input.value;

    code.removeAttribute('data-highlighted');
    code.className = '';
    block.classList.remove('is-editing');
    if (window.hljs) hljs.highlightElement(code);
}

function setClipboard(element) {
    navigator.clipboard.writeText(element.textContent);
}

const tableSaveTimers = new WeakMap()
const activeTableCells = new WeakMap()

document.addEventListener('focusin', event => {
    const cell = event.target.closest?.('.table-cell-input')
    if (!cell) return
    const tableBlock = cell.closest('.table-block')
    if (tableBlock) {
        activeTableCells.set(tableBlock, cell)
    }
})

function getActiveTableCellPosition(tableBlock) {
    const table = tableBlock?.querySelector('table')
    if (!table) return null

    const active = document.activeElement?.classList?.contains('table-cell-input') &&
        tableBlock.contains(document.activeElement)
        ? document.activeElement
        : activeTableCells.get(tableBlock)

    if (!active || !tableBlock.contains(active)) return null

    const tr = active.closest('tr')
    const cellWrapper = active.closest('th, td')
    if (!tr || !cellWrapper) return null

    const allRows = Array.from(table.querySelectorAll('tr'))
    const rowIndex = allRows.indexOf(tr)
    const colIndex = Array.from(tr.children).indexOf(cellWrapper)
    if (rowIndex === -1 || colIndex === -1) return null

    return { table, tr, rowIndex, colIndex }
}

function scheduleTableSave(tableBlock) {
    if (!tableBlock) return
    const prevTimer = tableSaveTimers.get(tableBlock)
    if (prevTimer) clearTimeout(prevTimer)
    const timer = setTimeout(() => {
        saveTableBlock(tableBlock)
    }, 800)
    tableSaveTimers.set(tableBlock, timer)
}

function saveTableBlock(tableBlock) {
    if (!tableBlock) return
    const prevTimer = tableSaveTimers.get(tableBlock)
    if (prevTimer) {
        clearTimeout(prevTimer)
        tableSaveTimers.delete(tableBlock)
    }

    const rows = Array.from(tableBlock.querySelectorAll('tr')).map(tr =>
        Array.from(tr.querySelectorAll('.table-cell-input')).map(cell => cell.value)
    )

    htmx.ajax(
        'POST',
        `/notes/${tableBlock.dataset.noteId}/blocks/${tableBlock.dataset.blockId}/text`,
        {
            swap: 'none',
            values: {
                text: JSON.stringify({ rows }),
            },
        }
    )
}

function createTableCell(isHeader = false) {
    const cellTag = isHeader ? 'th' : 'td'
    const wrapper = document.createElement(cellTag)
    const textarea = document.createElement('textarea')
    textarea.className = isHeader ? 'table-cell-input table-cell-header' : 'table-cell-input'
    textarea.rows = 1
    textarea.setAttribute('oninput', "scheduleTableSave(this.closest('.table-block'))")
    textarea.setAttribute('onkeydown', 'handleTableCellKeyDown(event, this)')
    wrapper.appendChild(textarea)
    return wrapper
}

function addTableRow(tableBlock) {
    const tbody = tableBlock?.querySelector('tbody')
    const headerRow = tableBlock?.querySelector('thead tr')
    if (!tbody || !headerRow) return null

    const colCount = headerRow.children.length
    const tr = document.createElement('tr')
    for (let i = 0; i < colCount; i++) {
        tr.appendChild(createTableCell(false))
    }

    const pos = getActiveTableCellPosition(tableBlock)
    if (pos && pos.tr.parentElement === tbody) {
        tbody.insertBefore(tr, pos.tr.nextElementSibling)
    } else if (pos && pos.tr.parentElement?.tagName === 'THEAD') {
        tbody.insertBefore(tr, tbody.firstElementChild)
    } else {
        tbody.appendChild(tr)
    }

    saveTableBlock(tableBlock)
    const focusCol = pos ? pos.colIndex : 0
    const targetCell = tr.children[focusCol]?.querySelector('.table-cell-input') ?? tr.querySelector('.table-cell-input')
    targetCell?.focus()
    return targetCell
}

function addTableCol(tableBlock) {
    const table = tableBlock?.querySelector('table')
    if (!table) return

    const pos = getActiveTableCellPosition(tableBlock)
    const insertAfterCol = pos ? pos.colIndex : -1

    table.querySelectorAll('thead tr').forEach(tr => {
        const ref = insertAfterCol >= 0 ? tr.children[insertAfterCol]?.nextElementSibling ?? null : null
        tr.insertBefore(createTableCell(true), ref)
    })
    table.querySelectorAll('tbody tr').forEach(tr => {
        const ref = insertAfterCol >= 0 ? tr.children[insertAfterCol]?.nextElementSibling ?? null : null
        tr.insertBefore(createTableCell(false), ref)
    })

    saveTableBlock(tableBlock)
    if (pos) {
        const newCol = insertAfterCol + 1
        pos.tr.children[newCol]?.querySelector('.table-cell-input')?.focus()
    }
}

function removeTableRow(tableBlock) {
    const tbody = tableBlock?.querySelector('tbody')
    if (!tbody || tbody.rows.length <= 1) return

    const pos = getActiveTableCellPosition(tableBlock)
    const targetTr = (pos && pos.tr.parentElement === tbody)
        ? pos.tr
        : tbody.rows[tbody.rows.length - 1]
    const nextFocusTr = targetTr.nextElementSibling ?? targetTr.previousElementSibling
    const focusCol = pos ? pos.colIndex : 0

    targetTr.remove()
    saveTableBlock(tableBlock)
    nextFocusTr?.children[focusCol]?.querySelector('.table-cell-input')?.focus()
}

function removeTableCol(tableBlock) {
    const table = tableBlock?.querySelector('table')
    const headerRow = table?.querySelector('thead tr')
    if (!table || !headerRow || headerRow.children.length <= 1) return

    const pos = getActiveTableCellPosition(tableBlock)
    const targetCol = pos ? pos.colIndex : headerRow.children.length - 1
    table.querySelectorAll('tr').forEach(tr => {
        if (tr.children[targetCol]) tr.children[targetCol].remove()
    })

    saveTableBlock(tableBlock)
    if (pos) {
        const nextCol = Math.min(targetCol, headerRow.children.length - 1)
        pos.tr.children[nextCol]?.querySelector('.table-cell-input')?.focus()
    }
}

function handleTableCellKeyDown(event, cell) {
    if (event.isComposing) return
    const tableBlock = cell.closest('.table-block')
    if (!tableBlock) return

    if (event.key === 'Escape') {
        event.preventDefault()
        tableBlock.focus()
        return
    }

    if (event.key === 'Tab') {
        event.preventDefault()
        const cells = Array.from(tableBlock.querySelectorAll('.table-cell-input'))
        const index = cells.indexOf(cell)
        if (event.shiftKey) {
            if (index > 0) cells[index - 1].focus()
        } else if (index >= 0 && index < cells.length - 1) {
            cells[index + 1].focus()
        } else {
            const newCell = addTableRow(tableBlock)
            newCell?.closest('tr')?.querySelector('.table-cell-input')?.focus()
        }
        return
    }

    if (event.key === 'Enter' && !event.shiftKey) {
        event.preventDefault()
        const tr = cell.closest('tr')
        const cellWrapper = cell.closest('th, td')
        const colIndex = Array.from(tr.children).indexOf(cellWrapper)
        const allRows = Array.from(tableBlock.querySelectorAll('tr'))
        const rowIndex = allRows.indexOf(tr)
        if (rowIndex >= 0 && rowIndex < allRows.length - 1) {
            allRows[rowIndex + 1].children[colIndex]?.querySelector('.table-cell-input')?.focus()
        } else {
            addTextBlockAfter(tableBlock, tableBlock.dataset.noteId, tableBlock.dataset.blockId)
        }
    }
}

async function importMarkdownFromFile(input, noteId, blockId) {
    const file = input.files?.[0]
    if (!file) return

    try {
        const markdown = await file.text()
        await importMarkdownText(input, noteId, blockId, markdown)
    } finally {
        input.value = ''
        closeMenu(input)
    }
}

async function importMarkdownFromClipboard(button, noteId, blockId) {
    closeMenu(button)
    if (!navigator.clipboard?.readText) {
        alert('无法访问剪贴板（需要 HTTPS 或 localhost 环境）。')
        return
    }

    let markdown
    try {
        markdown = await navigator.clipboard.readText()
    } catch (err) {
        alert('读取剪贴板失败：' + (err?.message || err))
        return
    }

    if (!markdown || !markdown.trim()) {
        return
    }

    await importMarkdownText(button, noteId, blockId, markdown)
}

function importMarkdownText(element, noteId, blockId, markdown) {
    if (!markdown || !markdown.trim()) return Promise.resolve()

    const currentBlock = getBlockContainer(element)
    if (!currentBlock) return Promise.resolve()

    const anchorId = currentBlock.id
    return htmx.ajax(
        'POST',
        `/notes/${noteId}/blocks/${blockId}/import-markdown`,
        {
            source: element,
            values: { markdown },
            target: currentBlock,
            swap: 'afterend'
        }
    ).then(() => focusBlock(document.getElementById(anchorId)?.nextElementSibling, 'start'))
}

function executeNoteBlockCommand(commandId, input) {
    const currentBlock = getBlockContainer(input)
    const noteId = input.dataset.noteId
    const blockId = input.dataset.blockId

    if (!currentBlock || !noteId || !blockId) return

    if (commandId === 'delete') {
        deleteBlock(input, noteId, blockId)
        return
    }

    if (commandId === 'import_file') {
        input.value = ''
        currentBlock.querySelector('.block-menu input[type="file"]')?.click()
        return
    }

    if (commandId === 'import_clipboard') {
        input.value = ''
        importMarkdownFromClipboard(input, noteId, blockId)
        return
    }

    const targetId = currentBlock.id
    const focusPosition = (commandId === 'code' || commandId === 'table') ? 'edit' : 'start'
    htmx.ajax(
        'POST',
        `/notes/${noteId}/blocks/${blockId}/change-type?type=${commandId}`,
        {
            target: `#${targetId}`,
            swap: 'outerHTML',
            values: { text: '' },
        }
    ).then(() => focusBlock(document.getElementById(targetId), focusPosition))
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

const noteSlashCommand = createSlashCommandMenu({
    selector: '.text-block',
    onExecute: executeNoteBlockCommand,
})
