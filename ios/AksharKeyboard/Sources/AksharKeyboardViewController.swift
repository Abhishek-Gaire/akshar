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

import UIKit

@MainActor
public final class AksharKeyboardViewController: UIInputViewController {
    private var keyboardView: AksharKeyboardLayoutView?
    private var viewModel: AksharKeyboardViewModel?
    private var documentSink: KeyboardDocumentSink?
    private var lastDocumentIdentifier: UUID?

    public override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = UIColor(red: 250 / 255, green: 246 / 255, blue: 240 / 255, alpha: 1)
        do {
            let engine = try KmpAksharLinguisticsBridge()
            let sink = KeyboardDocumentSink(proxy: textDocumentProxy)
            let model = AksharKeyboardViewModel(engine: engine, documentSink: sink)
            let keyboard = AksharKeyboardLayoutView(viewModel: model)
            keyboard.setNeedsGlobeKey(needsInputModeSwitchKey)

            documentSink = sink
            viewModel = model
            keyboardView = keyboard
            keyboard.translatesAutoresizingMaskIntoConstraints = false
            view.addSubview(keyboard)
            NSLayoutConstraint.activate([
                keyboard.leadingAnchor.constraint(equalTo: view.leadingAnchor),
                keyboard.trailingAnchor.constraint(equalTo: view.trailingAnchor),
                keyboard.topAnchor.constraint(equalTo: view.topAnchor),
                keyboard.bottomAnchor.constraint(equalTo: view.bottomAnchor),
                view.heightAnchor.constraint(equalToConstant: 300),
            ])
            configureGlobeKey()
        } catch {
            showStartupError(error.localizedDescription)
        }
    }

    public override func viewWillAppear(_ animated: Bool) {
        super.viewWillAppear(animated)
        keyboardView?.setNeedsGlobeKey(needsInputModeSwitchKey)
        configureGlobeKey()
    }

    public override func textDidChange(_ textInput: (any UITextInput)?) {
        super.textDidChange(textInput)
        let currentDocumentIdentifier = textDocumentProxy.documentIdentifier
        if let lastDocumentIdentifier,
           currentDocumentIdentifier != lastDocumentIdentifier {
            viewModel?.handleContextDidChange()
        }
        lastDocumentIdentifier = currentDocumentIdentifier
        keyboardView?.setNeedsGlobeKey(needsInputModeSwitchKey)
        configureGlobeKey()
    }

    public override func didReceiveMemoryWarning() {
        super.didReceiveMemoryWarning()
        viewModel?.handleMemoryWarning()
    }

    public override func viewWillDisappear(_ animated: Bool) {
        super.viewWillDisappear(animated)
        viewModel?.handleContextDidChange()
    }

    private func configureGlobeKey() {
        guard needsInputModeSwitchKey, let button = keyboardView?.globeButton else { return }
        button.removeTarget(self, action: #selector(handleInputModeList(from:with:)), for: .allTouchEvents)
        button.addTarget(self, action: #selector(handleInputModeList(from:with:)), for: .allTouchEvents)
    }

    private func showStartupError(_ message: String) {
        let label = UILabel()
        label.text = message
        label.textColor = .secondaryLabel
        label.font = .preferredFont(forTextStyle: .footnote)
        label.numberOfLines = 0
        label.textAlignment = .center
        label.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(label)
        NSLayoutConstraint.activate([
            label.leadingAnchor.constraint(equalTo: view.leadingAnchor, constant: 20),
            label.trailingAnchor.constraint(equalTo: view.trailingAnchor, constant: -20),
            label.centerYAnchor.constraint(equalTo: view.centerYAnchor),
        ])
    }
}

private final class KeyboardDocumentSink: AksharTextDocumentSink {
    private weak var proxy: (any UITextDocumentProxy)?

    init(proxy: any UITextDocumentProxy) {
        self.proxy = proxy
    }

    var documentContextBeforeInput: String {
        proxy?.documentContextBeforeInput ?? ""
    }

    func applyComposeResult(_ result: AksharComposeResult) {
        guard let proxy else { return }
        for _ in 0..<result.deleteUtf16UnitsBeforeCursor {
            proxy.deleteBackward()
        }
        if !result.insertText.isEmpty {
            proxy.insertText(result.insertText)
        }
    }

    func deletePlatformBackward() {
        proxy?.deleteBackward()
    }
}
