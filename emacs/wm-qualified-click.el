;;; wm-qualified-click.el --- Inspectable War Machine click entrypoint -*- lexical-binding: t; -*-

;; A click is launched as a compilation-history compilation while Dramaturge
;; records the Android frame.  This file does not grant firing authority: the
;; interactive command asks for it and the shell wrapper requires the grant.

(require 'compile)

(defconst wm-qualified-click-root "/home/joe/code/futon2")
(defconst wm-qualified-click-dramaturge
  "/home/joe/code/futon4/dev/dramaturge-capture.el")

(defun wm-qualified-click--android-frame ()
  (seq-find (lambda (frame)
              (eq (window-system frame) 'android))
            (frame-list)))

(defun wm-qualified-click-ready-p ()
  "Return non-nil when history and visual capture can both record a click."
  (and (bound-and-true-p compilation-history-mode)
       (file-writable-p compilation-history-db-file)
       (wm-qualified-click--android-frame)
       (file-readable-p wm-qualified-click-dramaturge)))

(defun wm-qualified-click-preflight ()
  "Run the non-firing qualification preflight in compilation history."
  (interactive)
  (let ((default-directory wm-qualified-click-root))
    (compilation-start "scripts/wm_qualified_click.sh --preflight")))

(defun wm-qualified-click (&optional task)
  "With explicit confirmation, run one visually recorded canonical click.
TASK, when non-nil, is passed to the existing canonical launcher."
  (interactive (list (let ((value (read-string "Existing screened task (blank = select): ")))
                       (unless (string-empty-p value) value))))
  (unless (wm-qualified-click-ready-p)
    (user-error "WM click needs compilation-history and an Android capture frame"))
  (unless (yes-or-no-p "Authorize one real War Machine click? ")
    (user-error "Click not authorized"))
  (load wm-qualified-click-dramaturge nil nil)
  (let* ((frame (wm-qualified-click--android-frame))
         (default-directory wm-qualified-click-root)
         (process-environment (cons "WM_CLICK_AUTHORIZED=1" process-environment))
         (command (concat "scripts/wm_qualified_click.sh --run"
                          (if task (concat " --task " (shell-quote-argument task)) ""))))
    (with-selected-frame frame (dramaturge-capture-start))
    (let ((buffer (compilation-start command)))
      (with-current-buffer buffer
        (add-hook 'compilation-finish-functions
                  (lambda (_buffer _message)
                    (with-selected-frame frame
                      (let ((bundle (dramaturge-capture-stop 'wm-click-finished)))
                        (message "WM click capture: %s" bundle))))
                  nil t))
      buffer)))

(provide 'wm-qualified-click)
;;; wm-qualified-click.el ends here
