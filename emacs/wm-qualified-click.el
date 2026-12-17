;;; wm-qualified-click.el --- Inspectable War Machine click entrypoint -*- lexical-binding: t; -*-

;; A click is launched as a compilation-history compilation.  Dramaturge may
;; record an Android frame when one is attached, but GUI capture is not part of
;; admission or qualification.  This file does not grant firing authority: the
;; interactive command asks for it and the shell wrapper requires the grant.

(require 'compile)

(defconst wm-qualified-click-root "/home/joe/code/futon2")
(defconst wm-qualified-click-dramaturge
  "/home/joe/code/futon4/dev/dramaturge-capture.el")
(defconst wm-qualified-click-evidence-root
  "/home/joe/storage/wm-evidence/runs")
(defconst wm-qualified-click-ledger
  "/home/joe/storage/wm-evidence-ledger")
(defconst wm-qualified-click-lean-root
  "/home/joe/worktrees/mathlib4-c15-turn")

(defcustom wm-qualified-click-replay-recording t
  "When non-nil, retain compact digest-chained WM replay milestones.
Set this to nil after the qualification build to stop replay recording."
  :type 'boolean
  :group 'tools)

(defun wm-qualified-click--android-frame ()
  (seq-find (lambda (frame)
              (eq (window-system frame) 'android))
            (frame-list)))

(defun wm-qualified-click-ready-p ()
  "Return non-nil when compilation history can record a click.
Android capture is opportunistic and never gates a machine run."
  (and (bound-and-true-p compilation-history-mode)
       (file-writable-p compilation-history-db-file)))

(defun wm-qualified-click-preflight ()
  "Run the non-firing qualification preflight in compilation history."
  (interactive)
  (let ((default-directory wm-qualified-click-root))
    (compilation-start "scripts/wm_qualified_click.sh --preflight")))

(defun wm-qualified-click--history-row (id)
  "Return the persisted compilation-history row for ID."
  (let ((db (sqlite-open compilation-history-db-file)))
    (unwind-protect
        (car (sqlite-select
              db
              "SELECT start_time, end_time, exit_code, killed, git_commit, compile_command FROM compilations WHERE id = ?"
              (vector id)))
      (sqlite-close db))))

(defun wm-qualified-click--finalize (buffer evidence-dir)
  "Asynchronously generate and check BUFFER's certificate for EVIDENCE-DIR."
  (with-current-buffer buffer
    (let* ((record compilation-history-record)
           (history-id (compilation-history-record-id record))
           (row (wm-qualified-click--history-row history-id))
           ;; `sqlite-select' returns each row as a list in the Emacs build
           ;; used by the WM server.  Do not assume a vector here.
           (started-at (nth 0 row))
           (ended-at (nth 1 row))
           (exit-code (or (nth 2 row) -1))
           (killed (not (zerop (or (nth 3 row) 0))))
           (git-commit (or (nth 4 row) "unknown"))
           (command (nth 5 row))
           (state (cond (killed "killed") ((zerop exit-code) "success") (t "failure")))
           (authorization (expand-file-name "authorization.txt" evidence-dir))
           (roster (expand-file-name "roster.json" evidence-dir))
           (output (get-buffer-create "*wm-qualified-finalize*"))
           (command
            (list "clojure" "-M" "-m" "wm-qualified-finalize"
                  "--root" wm-qualified-click-root
                  "--dir" evidence-dir
                  "--history-id" history-id
                  "--db" compilation-history-db-file
                  "--command" command
                  "--started-at" started-at
                  "--ended-at" ended-at
                  "--state" state
                  "--exit-code" (number-to-string exit-code)
                  "--git-commit" git-commit
                  "--authorization" authorization
                  "--roster" roster
                  "--fallback" (file-name-nondirectory
                                  (directory-file-name evidence-dir))
                  "--lean-root" wm-qualified-click-lean-root
                  "--ledger" wm-qualified-click-ledger)))
      (with-current-buffer output (erase-buffer))
      (message "WM click finished; certificate finalization started asynchronously")
      (make-process
       :name "wm-qualified-finalize"
       :buffer output
       :command command
       :noquery t
       :sentinel
       (lambda (process _event)
         (when (memq (process-status process) '(exit signal))
           (if (and (eq (process-status process) 'exit)
                    (zerop (process-exit-status process)))
               (message "WM runtime certificate committed; evidence: %s"
                        evidence-dir)
             (display-buffer output)
             (message
              "WM evidence finalization failed (exit %s); raw evidence retained at %s"
              (process-exit-status process) evidence-dir))))))))

(defun wm-qualified-click (&optional task)
  "Run one evidence-recorded canonical click.
Invoking this command is the explicit authorization.  With a prefix argument,
ask for TASK; the ordinary command performs task selection without entering a
minibuffer before its status buffer exists."
  (interactive
   (list (when current-prefix-arg
           (let ((value (read-string "Existing screened task: ")))
             (unless (string-empty-p value) value)))))
  (unless (wm-qualified-click-ready-p)
    (user-error "WM click needs writable compilation-history"))
  (let* ((frame (wm-qualified-click--android-frame))
         (stamp (format-time-string "%Y%m%dT%H%M%S" nil t))
         (evidence-dir (expand-file-name
                        (format "%s-%06x" stamp (random #x1000000))
                        wm-qualified-click-evidence-root))
         (authorization (expand-file-name "authorization.txt" evidence-dir))
         (default-directory wm-qualified-click-root)
         (process-environment
          (append (list "WM_CLICK_AUTHORIZED=1"
                        (concat "WM_EVIDENCE_DIR=" evidence-dir)
                        (concat "WM_AUTHORIZATION_REF=" authorization)
                        (concat "FUTON_WM_REPLAY_RECORDING="
                                (if wm-qualified-click-replay-recording "1" "0"))
                        ;; Build-time bounded structural search.  This may be
                        ;; set to 0 later without changing the selection law.
                        "FUTON_WM_CASCADE_REFINEMENT_BUDGET=4"
                        ;; Independent checked observations used to resolve a
                        ;; tied cascade family.  Each spends one reviewer-seat
                        ;; call only after its replay intent is durable.
                        "FUTON_WM_CASCADE_OBSERVATION_BUDGET=2")
                  process-environment))
         (command (concat "scripts/wm_qualified_click.sh --run"
                          (if task (concat " --task " (shell-quote-argument task)) ""))))
    (make-directory evidence-dir t)
    (write-region
     (format "authorized-at: %s\nsource: interactive M-x wm-qualified-click\nbuffer: %s\ncommand: %s\n"
             (format-time-string "%FT%TZ" nil t) (buffer-name) command)
     nil authorization nil 'silent)
    (when (and frame (file-readable-p wm-qualified-click-dramaturge))
      (load wm-qualified-click-dramaturge nil nil)
      (with-selected-frame frame (dramaturge-capture-start)))
    (let ((buffer (compilation-start command)))
      (display-buffer buffer)
      (message "WM qualified click started; evidence: %s" evidence-dir)
      (with-current-buffer buffer
        (add-hook 'compilation-finish-functions
                  (lambda (_buffer _message)
                    (when (and frame (fboundp 'dramaturge-capture-stop))
                      (with-selected-frame frame
                        (let ((bundle (dramaturge-capture-stop 'wm-click-finished)))
                          (message "WM click capture: %s" bundle))))
                    (wm-qualified-click--finalize _buffer evidence-dir))
                  90 t))
      buffer)))

(provide 'wm-qualified-click)
;;; wm-qualified-click.el ends here
