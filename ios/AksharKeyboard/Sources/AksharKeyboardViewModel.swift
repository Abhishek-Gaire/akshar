/*
 * Copyright (C) 2026 The Akshar Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

import Foundation

#if canImport(Combine)
import Combine
#endif

// MARK: - Host Document Sink (UIKit-Free Abstraction Over UITextDocumentProxy)

/// Minimal host text-field contract mirroring what iOS `UITextDocumentProxy` actually supports.
///
/// Weeks 6–10 wiring note: in the Xcode `AksharKeyboardExtension` target, a thin adapter wraps
/// `UIInputViewController.textDocumentProxy`:
/// - `documentContextBeforeInput` returns `proxy.documentContextBeforeInput ?? ""`
/// - `applyComposeResult(_:)` deletes `deleteUtf16UnitsBeforeCursor` UTF-16 units before the cursor
///   and calls `proxy.insertText(result.insertText)`
/// - `deletePlatformBackward()` invokes `proxy.deleteBackward()` once (preserving atomic emoji ZWJ
///   and regional-indicator flag deletion).
public protocol AksharTextDocumentSink: AnyObject {
    /// Text immediately preceding the cursor (may be a finite window on iOS).
    var documentContextBeforeInput: String { get }

    /// Atomically applies a composition or candidate replacement edit.
    func applyComposeResult(_ result: AksharComposeResult)

    /// Delegates a single backspace press to the platform's grapheme-cluster deletion.
    func deletePlatformBackward()
}

// MARK: - 1-Tap Revert State

/// Captures the most recent auto-committed replacement so the user can restore their exact raw
/// input with a single tap on the revert chip (or an immediate backspace press).
public struct AksharRevertRecord: Equatable, Hashable, Sendable {
    public let rawTyped: String
    public let committedText: String
    public let trailingDelimiter: String
    public let mode: AksharInputMode

    public init(
        rawTyped: String,
        committedText: String,
        trailingDelimiter: String,
        mode: AksharInputMode
    ) {
        self.rawTyped = rawTyped
        self.committedText = committedText
        self.trailingDelimiter = trailingDelimiter
        self.mode = mode
    }

    /// Total UTF-16 code units inserted into the host field by the auto-commit (`committedText + trailingDelimiter`).
    public var committedUtf16Length: Int {
        committedText.utf16.count + trailingDelimiter.utf16.count
    }

    /// Compact label for the candidate strip revert chip (e.g. `↩ "namaste"`).
    public var chipTitle: String {
        "↩ \"\(rawTyped)\""
    }
}

// MARK: - Keyboard State Coordinator (Weeks 6–10 Scaffold)

/// Platform-independent Swift state coordinator for Akshar's iOS keyboard extension and companion
/// typing sandbox.
///
/// **Status (Honest Disclosure):** This class is a **Weeks 6–10 architectural scaffold** ready for
/// Xcode UIKit (`UIInputViewController`) and SwiftUI view wiring on macOS. It owns zero UIKit/SwiftUI
/// views and duplicates zero linguistic algorithms - all composition, transliteration, deletion,
/// prediction, and conservative autocorrection flow through `AksharLinguisticsEngine`
/// (`NepaliLinguisticsKit.xcframework`).
///
/// Observation note: conforms to `ObservableObject` (`Combine`) when built on Apple platforms so it
/// drives both UIKit (`UIInputViewController` via `AnyCancellable`) and SwiftUI (`@StateObject` /
/// `@ObservedObject`) across iOS 15–18+. When targeting iOS 17+ exclusively, this coordinator can also
/// be migrated cleanly to Swift `@Observable`.
@MainActor
public final class AksharKeyboardViewModel {

    // MARK: Observable State

    #if canImport(Combine)
    @Published public private(set) var mode: AksharInputMode
    @Published public var bakamanVariant: AksharBakamanVariant
    @Published public var preetiIkarReorder: Bool
    /// Direct Devanagari typing is suggestions-only by default (opt-in conservative autocorrect).
    @Published public var conservativeNepaliAutocorrectOptIn: Bool
    @Published public var englishAutocorrectEnabled: Bool
    @Published public var allowPossiblyOffensiveSuggestions: Bool
    @Published public var backspaceRevertsAutoCommit: Bool
    /// When `true` (Incognito mode or `isSecureTextEntry` field), rejection learning is suppressed.
    @Published public var isPrivateSession: Bool

    /// Active token being composed (Latin buffer in Romanized/English; current Devanagari token in Bakaman/Direct).
    @Published public private(set) var composingBuffer: String = ""
    /// Last committed word in the current sentence, used for contextual bigram boosting.
    @Published public private(set) var previousCommittedWord: String?
    /// Ranked suggestions for the candidate strip.
    @Published public private(set) var candidates: [AksharCandidate] = []
    /// Pending 1-tap revert state after an automatic replacement on space/punctuation.
    @Published public private(set) var pendingRevert: AksharRevertRecord?
    #else
    public private(set) var mode: AksharInputMode
    public var bakamanVariant: AksharBakamanVariant
    public var preetiIkarReorder: Bool
    public var conservativeNepaliAutocorrectOptIn: Bool
    public var englishAutocorrectEnabled: Bool
    public var allowPossiblyOffensiveSuggestions: Bool
    public var backspaceRevertsAutoCommit: Bool
    public var isPrivateSession: Bool

    public private(set) var composingBuffer: String = ""
    public private(set) var previousCommittedWord: String?
    public private(set) var candidates: [AksharCandidate] = []
    public private(set) var pendingRevert: AksharRevertRecord?
    #endif

    /// Maximum candidates requested for the iOS candidate bar.
    public let maxCandidates: Int

    private let engine: AksharLinguisticsEngine
    private weak var documentSink: AksharTextDocumentSink?

    // MARK: Derived Diagnostics

    /// `true` when backed by the compiled KMP `NepaliLinguisticsKit.xcframework`.
    public var isNativeCoreLinked: Bool { engine.isNativeCoreLinked }

    /// Diagnostic message surfaced honestly when running against `UnlinkedAksharLinguisticsStub`.
    public var bridgeDiagnosticMessage: String? { engine.bridgeUnavailableError?.localizedDescription }

    /// `true` when the candidate bar should display the 1-tap revert chip.
    public var canRevertLastAutoCommit: Bool { pendingRevert != nil }

    /// Localized/compact title for the 1-tap revert chip, or `nil` when no revert is pending.
    public var revertChipTitle: String? { pendingRevert?.chipTitle }

    // MARK: Lifecycle

    public init(
        engine: AksharLinguisticsEngine,
        documentSink: AksharTextDocumentSink? = nil,
        initialMode: AksharInputMode = .bakaman,
        bakamanVariant: AksharBakamanVariant = .mppTraditional,
        preetiIkarReorder: Bool = false,
        conservativeNepaliAutocorrectOptIn: Bool = false,
        englishAutocorrectEnabled: Bool = true,
        allowPossiblyOffensiveSuggestions: Bool = false,
        backspaceRevertsAutoCommit: Bool = true,
        isPrivateSession: Bool = false,
        maxCandidates: Int = 5
    ) {
        self.engine = engine
        self.documentSink = documentSink
        self.mode = initialMode
        self.bakamanVariant = bakamanVariant
        self.preetiIkarReorder = preetiIkarReorder
        self.conservativeNepaliAutocorrectOptIn = conservativeNepaliAutocorrectOptIn
        self.englishAutocorrectEnabled = englishAutocorrectEnabled
        self.allowPossiblyOffensiveSuggestions = allowPossiblyOffensiveSuggestions
        self.backspaceRevertsAutoCommit = backspaceRevertsAutoCommit
        self.isPrivateSession = isPrivateSession
        self.maxCandidates = max(1, maxCandidates)
    }

    /// Attaches (or swaps) the host document sink (e.g. a `UITextDocumentProxy` adapter).
    public func attachDocumentSink(_ sink: AksharTextDocumentSink?) {
        self.documentSink = sink
    }

    // MARK: Mode Switching

    /// Switches to a specific input mode, cleanly flushing any active composing buffer.
    public func setInputMode(_ newMode: AksharInputMode) {
        guard newMode != mode else { return }
        composingBuffer = ""
        pendingRevert = nil
        candidates = []
        mode = newMode
        refreshNextWordCandidatesIfApplicable()
    }

    /// Cycles across enabled input modes (Bakaman -> Romanized -> Direct Alphabet -> English).
    public func cycleInputMode(within enabledModes: [AksharInputMode] = AksharInputMode.allCases) {
        guard !enabledModes.isEmpty else { return }
        if let index = enabledModes.firstIndex(of: mode) {
            let nextIndex = enabledModes.index(after: index)
            let target = nextIndex < enabledModes.endIndex ? enabledModes[nextIndex] : enabledModes[0]
            setInputMode(target)
        } else {
            setInputMode(enabledModes[0])
        }
    }

    // MARK: Key Input Handling

    /// Handles a touch-keyboard Devanagari keycap output in `.bakaman` or `.directAlphabet` mode.
    ///
    /// Routes through `DevanagariUnicodeComposer.compose` (logical order or opt-in Preeti `ि` reorder)
    /// and updates Devanagari completions / suggestions.
    public func handleDevanagariKeyOutput(_ output: String) {
        guard !output.isEmpty else { return }
        pendingRevert = nil

        let preceding = documentSink?.documentContextBeforeInput ?? composingBuffer
        let usePreetiReorder = (mode == .bakaman) && preetiIkarReorder
        let edit = engine.compose(
            precedingText: preceding,
            toInsert: output,
            preetiIkarReorder: usePreetiReorder
        )
        documentSink?.applyComposeResult(edit)
        composingBuffer = edit.applying(to: composingBuffer)
        refreshCandidates()
    }

    /// Handles a Latin key tap in `.romanized` or `.english` mode.
    ///
    /// Because iOS `UITextDocumentProxy` lacks a native composing-span API, the typed characters are
    /// inserted live into the host field while `composingBuffer` tracks their exact UTF-16 extent for
    /// atomic replacement when a candidate is selected or auto-committed.
    public func handleLatinKeyInput(_ text: String) {
        guard !text.isEmpty else { return }
        pendingRevert = nil

        documentSink?.applyComposeResult(
            AksharComposeResult(deleteUtf16UnitsBeforeCursor: 0, insertText: text)
        )
        composingBuffer += text
        refreshCandidates()
    }

    /// Handles an external Bluetooth/iPad hardware keyboard ASCII key across all four modes.
    public func handleHardwareAsciiKey(_ key: Character) {
        if key == " " || key == "\n" {
            handleDelimiter(String(key))
            return
        }
        switch mode {
        case .bakaman:
            if let mapped = engine.mapBakamanAsciiKey(key, variant: bakamanVariant) {
                handleDevanagariKeyOutput(mapped)
            } else {
                handleDelimiter(String(key))
            }
        case .directAlphabet:
            handleDevanagariKeyOutput(String(key))
        case .romanized, .english:
            handleLatinKeyInput(String(key))
        }
    }

    /// Handles a word-boundary delimiter such as space (`" "`), danda (`"।"`) or punctuation.
    ///
    /// Auto-commit rules mirror `:core:nepali-linguistics`:
    /// - `.romanized`: commits the single `isAutoCommit` Nepali candidate (if any); keeps English
    ///   code-switched words (`office`, `meeting`, ...) and bypassed tokens (URLs, `@handles`) verbatim.
    /// - `.english`: applies conservative auto-correction only when the engine marks `isAutoCommit`.
    /// - `.bakaman` / `.directAlphabet`: suggestions-only by default; auto-commits only when the user
    ///   explicitly opted into `conservativeNepaliAutocorrectOptIn` AND every engine gate passed.
    public func handleDelimiter(_ delimiter: String) {
        guard !delimiter.isEmpty else { return }

        let currentBuffer = composingBuffer
        let autoCandidate = candidates.first(where: { $0.isAutoCommit })

        let shouldAutoCommit: Bool = {
            guard !currentBuffer.isEmpty, let candidate = autoCandidate, candidate.text != currentBuffer else {
                return false
            }
            switch mode {
            case .romanized:
                return !candidate.isVerbatim
            case .english:
                return englishAutocorrectEnabled && !candidate.isVerbatim
            case .bakaman, .directAlphabet:
                return conservativeNepaliAutocorrectOptIn && !candidate.isVerbatim
            }
        }()

        if shouldAutoCommit, let candidate = autoCandidate {
            let edit = AksharComposeResult(
                deleteUtf16UnitsBeforeCursor: currentBuffer.utf16.count,
                insertText: candidate.text + delimiter
            )
            documentSink?.applyComposeResult(edit)
            pendingRevert = AksharRevertRecord(
                rawTyped: currentBuffer,
                committedText: candidate.text,
                trailingDelimiter: delimiter,
                mode: mode
            )
            updatePreviousWord(committed: candidate.text, delimiter: delimiter)
        } else {
            documentSink?.applyComposeResult(
                AksharComposeResult(deleteUtf16UnitsBeforeCursor: 0, insertText: delimiter)
            )
            pendingRevert = nil
            if !currentBuffer.isEmpty {
                updatePreviousWord(committed: currentBuffer, delimiter: delimiter)
            } else if Self.isSentenceBoundary(delimiter) {
                previousCommittedWord = nil
            }
        }

        composingBuffer = ""
        refreshNextWordCandidatesIfApplicable()
    }

    // MARK: Candidate Selection & 1-Tap Revert

    /// Commits a user-tapped candidate from the suggestion bar.
    public func selectCandidate(_ candidate: AksharCandidate, appendTrailingSpace: Bool = true) {
        let trailing = appendTrailingSpace ? " " : ""
        let deleteUnits = composingBuffer.utf16.count
        let edit = AksharComposeResult(
            deleteUtf16UnitsBeforeCursor: deleteUnits,
            insertText: candidate.text + trailing
        )
        documentSink?.applyComposeResult(edit)

        pendingRevert = nil
        composingBuffer = ""
        previousCommittedWord = candidate.text
        refreshNextWordCandidatesIfApplicable()
    }

    /// Reverts the most recent auto-committed replacement back to the user's exact raw input and
    /// records the rejection in `UserLexiconOverlay` (strictly a no-op when `isPrivateSession == true`).
    ///
    /// - Returns: `true` if a pending auto-commit was reverted.
    @discardableResult
    public func revertLastAutoCommit() -> Bool {
        guard let record = pendingRevert else { return false }

        let revertEdit = AksharComposeResult(
            deleteUtf16UnitsBeforeCursor: record.committedUtf16Length,
            insertText: record.rawTyped + record.trailingDelimiter
        )
        documentSink?.applyComposeResult(revertEdit)

        engine.recordAutocorrectRejection(
            rawTyped: record.rawTyped,
            rejectedText: record.committedText,
            isPrivateSession: isPrivateSession
        )

        pendingRevert = nil
        previousCommittedWord = Self.isSentenceBoundary(record.trailingDelimiter) ? nil : record.rawTyped
        refreshNextWordCandidatesIfApplicable()
        return true
    }

    // MARK: Devanagari-Aware Backspace

    /// Handles a backspace key tap with:
    /// 1. Optional 1-tap auto-commit revert if pressed immediately after an automatic replacement;
    /// 2. Live composing-buffer shrinking for Romanized/English modes;
    /// 3. Per-unit Devanagari deletion (`DevanagariDeletionEngine.charsToDeleteBeforeCursor`) peeling
    ///    one matra/virama/consonant at a time (or 2 units for `् + ZWJ/ZWNJ` / pending Preeti `ZWNJ + ि`);
    /// 4. Platform grapheme-cluster fallback (`deletePlatformBackward()`) for emoji and non-Devanagari text.
    public func handleBackspace() {
        if backspaceRevertsAutoCommit, pendingRevert != nil {
            _ = revertLastAutoCommit()
            return
        }
        pendingRevert = nil

        if mode.usesLatinComposingBuffer && !composingBuffer.isEmpty {
            let lastUnitCount = composingBuffer.last?.utf16.count ?? 1
            composingBuffer.removeLast()
            documentSink?.applyComposeResult(
                AksharComposeResult(deleteUtf16UnitsBeforeCursor: lastUnitCount, insertText: "")
            )
            refreshCandidates()
            return
        }

        let context = documentSink?.documentContextBeforeInput ?? composingBuffer
        if let unitsToDelete = engine.utf16UnitsToDeleteBeforeCursor(in: context) {
            guard unitsToDelete > 0 else { return }
            let edit = AksharComposeResult(deleteUtf16UnitsBeforeCursor: unitsToDelete, insertText: "")
            documentSink?.applyComposeResult(edit)
            if !composingBuffer.isEmpty {
                composingBuffer = edit.applying(to: composingBuffer)
            }
            refreshCandidates()
        } else {
            documentSink?.deletePlatformBackward()
            if !composingBuffer.isEmpty {
                composingBuffer.removeLast()
            }
            refreshCandidates()
        }
    }

    // MARK: Host Lifecycle & Jetsam Memory Pressure

    /// Call from `UIInputViewController.textDidChange(_:)` whenever the cursor moves or focus switches
    /// to a new text field. Immediately clears sensitive/stale buffers.
    public func handleContextDidChange(isSecureTextEntry: Bool = false) {
        composingBuffer = ""
        pendingRevert = nil
        previousCommittedWord = nil
        candidates = []
        if isSecureTextEntry {
            isPrivateSession = true
        }
    }

    /// Call from `UIInputViewController.didReceiveMemoryWarning()` to release transient caches and
    /// stay safely below Apple's ~30–48 MB Jetsam limit.
    public func handleMemoryWarning() {
        candidates = []
        pendingRevert = nil
        engine.purgeTransientCaches()
    }

    // MARK: Internal Candidate Refresh

    private func refreshCandidates() {
        let token = composingBuffer
        guard !token.isEmpty else {
            refreshNextWordCandidatesIfApplicable()
            return
        }

        switch mode {
        case .romanized:
            candidates = engine.transliterateRomanized(
                token,
                previousNepaliWord: previousCommittedWord,
                maxCandidates: maxCandidates,
                allowPossiblyOffensive: allowPossiblyOffensiveSuggestions
            )
        case .bakaman, .directAlphabet:
            if conservativeNepaliAutocorrectOptIn {
                candidates = engine.suggestNepaliCorrections(
                    typed: token,
                    previousWord: previousCommittedWord,
                    maxCandidates: maxCandidates,
                    conservativeAutocorrectOptIn: true,
                    allowPossiblyOffensive: allowPossiblyOffensiveSuggestions
                )
            } else {
                let completions = engine.predictNepaliCompletions(
                    devanagariPrefix: token,
                    previousNepaliWord: previousCommittedWord,
                    maxCandidates: maxCandidates,
                    allowPossiblyOffensive: allowPossiblyOffensiveSuggestions
                )
                if completions.isEmpty {
                    candidates = engine.suggestNepaliCorrections(
                        typed: token,
                        previousWord: previousCommittedWord,
                        maxCandidates: maxCandidates,
                        conservativeAutocorrectOptIn: false,
                        allowPossiblyOffensive: allowPossiblyOffensiveSuggestions
                    )
                } else {
                    candidates = completions
                }
            }
        case .english:
            candidates = engine.suggestEnglish(
                composing: token,
                previousWord: previousCommittedWord,
                maxCandidates: maxCandidates,
                autocorrectEnabled: englishAutocorrectEnabled,
                allowPossiblyOffensive: allowPossiblyOffensiveSuggestions
            )
        }
    }

    private func refreshNextWordCandidatesIfApplicable() {
        guard composingBuffer.isEmpty, let previous = previousCommittedWord, !previous.isEmpty else {
            candidates = []
            return
        }
        switch mode {
        case .bakaman, .directAlphabet, .romanized:
            candidates = engine.predictNepaliNextWords(
                previousNepaliWord: previous,
                maxCandidates: maxCandidates,
                allowPossiblyOffensive: allowPossiblyOffensiveSuggestions
            )
        case .english:
            candidates = engine.suggestEnglish(
                composing: "",
                previousWord: previous,
                maxCandidates: maxCandidates,
                autocorrectEnabled: englishAutocorrectEnabled,
                allowPossiblyOffensive: allowPossiblyOffensiveSuggestions
            )
        }
    }

    private func updatePreviousWord(committed: String, delimiter: String) {
        if Self.isSentenceBoundary(delimiter) {
            previousCommittedWord = nil
        } else {
            previousCommittedWord = committed
        }
    }

    private static func isSentenceBoundary(_ delimiter: String) -> Bool {
        delimiter.contains("।") ||
            delimiter.contains("॥") ||
            delimiter.contains(".") ||
            delimiter.contains("?") ||
            delimiter.contains("!") ||
            delimiter.contains("\n")
    }
}

#if canImport(Combine)
extension AksharKeyboardViewModel: ObservableObject {}
#endif
