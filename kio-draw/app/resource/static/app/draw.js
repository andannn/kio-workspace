(function () {
    function initDrawEditor() {
        const editor = document.getElementById("draw-editor");
        const canvas = document.getElementById("draw-canvas");
        if (!editor || !canvas || canvas.dataset.initialized === "true") {
            return;
        }
        canvas.dataset.initialized = "true";

        const drawingId = editor.dataset.drawingId;
        const titleInput = document.getElementById("drawing-title");
        const saveBtn = document.getElementById("save-drawing-btn");
        const clearBtn = document.getElementById("clear-drawing-btn");
        const statusEl = document.getElementById("save-status");
        const initialDataEl = document.getElementById("initial-canvas-data");

        const ctx = canvas.getContext("2d");
        let isDrawing = false;
        let isSaving = false;

        function resetCanvasWhite() {
            ctx.save();
            ctx.fillStyle = "#ffffff";
            ctx.fillRect(0, 0, canvas.width, canvas.height);
            ctx.restore();
        }

        function configureBrush() {
            ctx.strokeStyle = "#000000";
            ctx.lineWidth = 3;
            ctx.lineCap = "round";
            ctx.lineJoin = "round";
        }

        function setStatus(text) {
            if (statusEl) {
                statusEl.textContent = text;
            }
        }

        resetCanvasWhite();
        configureBrush();

        const initialData = initialDataEl ? initialDataEl.value.trim() : "";
        if (initialData.startsWith("data:image/")) {
            const img = new Image();
            img.onload = function () {
                resetCanvasWhite();
                ctx.drawImage(img, 0, 0, canvas.width, canvas.height);
                configureBrush();
            };
            img.src = initialData;
        }

        function getCanvasPoint(event) {
            const rect = canvas.getBoundingClientRect();
            const scaleX = canvas.width / rect.width;
            const scaleY = canvas.height / rect.height;
            return {
                x: (event.clientX - rect.left) * scaleX,
                y: (event.clientY - rect.top) * scaleY,
            };
        }

        canvas.addEventListener("pointerdown", function (event) {
            if (event.button !== 0 && event.pointerType === "mouse") {
                return;
            }
            isDrawing = true;
            canvas.setPointerCapture(event.pointerId);
            const pt = getCanvasPoint(event);
            configureBrush();
            ctx.beginPath();
            ctx.moveTo(pt.x, pt.y);
            ctx.lineTo(pt.x + 0.01, pt.y + 0.01);
            ctx.stroke();
            setStatus("未保存");
        });

        canvas.addEventListener("pointermove", function (event) {
            if (!isDrawing) {
                return;
            }
            const pt = getCanvasPoint(event);
            ctx.lineTo(pt.x, pt.y);
            ctx.stroke();
        });

        function endStroke(event) {
            if (!isDrawing) {
                return;
            }
            isDrawing = false;
            if (canvas.hasPointerCapture(event.pointerId)) {
                canvas.releasePointerCapture(event.pointerId);
            }
        }

        canvas.addEventListener("pointerup", endStroke);
        canvas.addEventListener("pointercancel", endStroke);

        if (titleInput) {
            titleInput.addEventListener("input", function () {
                setStatus("未保存");
            });
        }

        if (clearBtn) {
            clearBtn.addEventListener("click", function () {
                resetCanvasWhite();
                configureBrush();
                setStatus("未保存");
            });
        }

        async function saveDrawing() {
            if (isSaving) {
                return;
            }
            isSaving = true;
            if (saveBtn) {
                saveBtn.disabled = true;
            }
            setStatus("保存中...");

            try {
                const title = titleInput ? titleInput.value.trim() || "Untitled" : "Untitled";
                const canvasData = canvas.toDataURL("image/png");
                const body = new URLSearchParams({
                    title: title,
                    canvasData: canvasData,
                });
                const response = await fetch(`/drawings/${drawingId}`, {
                    method: "PUT",
                    headers: {
                        "Content-Type": "application/x-www-form-urlencoded;charset=UTF-8",
                        "Accept": "application/json",
                    },
                    body: body.toString(),
                });

                if (response.status === 401) {
                    window.location.reload();
                    return;
                }

                if (!response.ok) {
                    setStatus("保存失败");
                    return;
                }

                const result = await response.json();
                const sidebarTitle = document.getElementById(`drawing-item-title-${drawingId}`);
                if (sidebarTitle && result.title) {
                    sidebarTitle.textContent = result.title;
                }
                if (titleInput && result.title) {
                    titleInput.value = result.title;
                }
                document.title = result.title || "Kdraw";
                setStatus("已保存");
            } catch (err) {
                setStatus("保存失败");
            } finally {
                isSaving = false;
                if (saveBtn) {
                    saveBtn.disabled = false;
                }
            }
        }

        if (saveBtn) {
            saveBtn.addEventListener("click", saveDrawing);
        }

        editor.addEventListener("keydown", function (event) {
            if ((event.metaKey || event.ctrlKey) && event.key.toLowerCase() === "s") {
                event.preventDefault();
                saveDrawing();
            }
        });
    }

    document.addEventListener("DOMContentLoaded", initDrawEditor);
    document.body.addEventListener("htmx:afterSwap", initDrawEditor);
})();
