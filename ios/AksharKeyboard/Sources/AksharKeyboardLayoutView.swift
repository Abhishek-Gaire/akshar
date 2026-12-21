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

import Combine
import UIKit

@MainActor
public final class AksharKeyboardLayoutView: UIView {
    private let viewModel: AksharKeyboardViewModel
    private let contentStack = UIStackView()
    private var cancellables = Set<AnyCancellable>()
    private var isShifted = false
    private var needsGlobeKey = false
    weak var globeButton: UIButton?

    /// Wires the system input-mode switcher onto every globe button this view creates.
    /// `render()` rebuilds all keys, so the controller must attach its target each time.
    public var inputModeSwitchHandler: ((UIButton) -> Void)?

    private let parchment = UIColor(red: 250 / 255, green: 246 / 255, blue: 240 / 255, alpha: 1)
    private let ink = UIColor(red: 27 / 255, green: 42 / 255, blue: 74 / 255, alpha: 1)
    private let modifier = UIColor(red: 234 / 255, green: 226 / 255, blue: 214 / 255, alpha: 1)
    private let accent = UIColor(red: 200 / 255, green: 16 / 255, blue: 46 / 255, alpha: 1)

    public init(viewModel: AksharKeyboardViewModel) {
        self.viewModel = viewModel
        super.init(frame: .zero)
        configure()
        render()
        viewModel.objectWillChange
            .receive(on: DispatchQueue.main)
            .sink { [weak self] _ in self?.render() }
            .store(in: &cancellables)
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) {
        fatalError("init(coder:) is not supported")
    }

    public func setNeedsGlobeKey(_ needsGlobeKey: Bool) {
        guard self.needsGlobeKey != needsGlobeKey else { return }
        self.needsGlobeKey = needsGlobeKey
        render()
    }

    private func configure() {
        backgroundColor = parchment
        contentStack.axis = .vertical
        contentStack.spacing = 5
        contentStack.translatesAutoresizingMaskIntoConstraints = false
        addSubview(contentStack)
        NSLayoutConstraint.activate([
            contentStack.leadingAnchor.constraint(equalTo: leadingAnchor, constant: 5),
            contentStack.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -5),
            contentStack.topAnchor.constraint(equalTo: topAnchor, constant: 4),
            contentStack.bottomAnchor.constraint(equalTo: bottomAnchor, constant: -5),
        ])
    }

    private func render() {
        contentStack.arrangedSubviews.forEach {
            contentStack.removeArrangedSubview($0)
            $0.removeFromSuperview()
        }

        contentStack.addArrangedSubview(candidateBar())
        for (index, row) in keyRows().enumerated() {
            contentStack.addArrangedSubview(makeRow(row, indent: index == 1 ? 12 : 0))
        }
        contentStack.addArrangedSubview(bottomRow())
    }

    private func candidateBar() -> UIView {
        let row = UIStackView()
        row.axis = .horizontal
        row.alignment = .center
        row.distribution = .fillEqually
        row.spacing = 4
        row.heightAnchor.constraint(equalToConstant: 34).isActive = true

        let candidates = viewModel.candidates
        if candidates.isEmpty {
            let brand = UILabel()
            brand.text = "\(viewModel.mode.nepaliDisplayName)  ·  Akshar"
            brand.font = .systemFont(ofSize: 14, weight: .semibold)
            brand.textColor = ink.withAlphaComponent(0.72)
            brand.textAlignment = .center
            row.addArrangedSubview(brand)
        } else {
            for candidate in candidates.prefix(5) {
                let button = UIButton(type: .system)
                button.setTitle(candidate.text, for: .normal)
                button.titleLabel?.font = .systemFont(ofSize: 16, weight: .medium)
                button.setTitleColor(ink, for: .normal)
                button.accessibilityLabel = "Suggestion \(candidate.text)"
                button.addAction(UIAction { [weak self] _ in
                    self?.viewModel.selectCandidate(candidate)
                }, for: .touchUpInside)
                row.addArrangedSubview(button)
            }
        }
        return row
    }

    private func keyRows() -> [[KeySpec]] {
        switch viewModel.mode {
        case .english, .romanized:
            return [
                Array("qwertyuiop").map { characterKey(String($0)) },
                Array("asdfghjkl").map { characterKey(String($0)) },
                [KeySpec(title: "⇧", kind: .shift, isModifier: true)] +
                    Array("zxcvbnm").map { characterKey(String($0)) } +
                    [KeySpec(title: "⌫", kind: .backspace, isModifier: true)],
            ]
        case .bakaman:
            let rows: [[(String, String)]] = [
                [("ञ", "॥"), ("ज्ञ", "श्र"), ("ई", "ओ"), ("घ", "औ"), ("द्ध", "ः"), ("छ", "ऽ"), ("ट", "्र"), ("ठ", "रु"), ("ड", "ड्ड"), ("ढ", "रू"), ("ण", "र्‍")],
                [("त्र", "त्त"), ("ध", "ड्ढ"), ("भ", "ऐ"), ("च", "द्व"), ("त", "ट्ट"), ("थ", "ठ्ठ"), ("ग", "ऊ"), ("ष", "क्ष"), ("य", "इ"), ("उ", "ए"), ("े", "ै")],
                [("ब", "आ"), ("क", "ङ्क"), ("म", "ङ्ग"), ("ा", "ँ"), ("न", "द्द"), ("ज", "झ"), ("व", "ो"), ("प", "फ"), ("ि", "ी"), ("स", "ट्ठ"), ("ु", "ू")],
                [("श", "क्क"), ("ह", "ह्म"), ("अ", "ऋ"), ("ख", "ॐ"), ("द", "ौ"), ("ल", "द्य"), ("ङ", "ृ"), ("्", "ं"), ("र", "र्")],
            ]
            return rows.enumerated().map { index, row in
                var keys = row.map { pair in
                    let output = isShifted ? pair.1 : pair.0
                    return KeySpec(title: output, kind: .direct(output), isModifier: false)
                }
                if index == rows.count - 1 {
                    keys.insert(KeySpec(title: "⇧", kind: .shift, isModifier: true), at: 0)
                    keys.append(KeySpec(title: "⌫", kind: .backspace, isModifier: true))
                }
                return keys
            }
        case .directAlphabet:
            // Mirrors Android's nepali_alphabet.json. Keycaps are listed one string per key:
            // splitting a String into Characters merges or splits conjuncts such as क्ष and ज्ञ
            // differently depending on the iOS Unicode version.
            let lower: [[String]] = [
                ["क", "ख", "ग", "घ", "ङ", "च", "छ", "ज", "झ", "ञ"],
                ["ट", "ठ", "ड", "ढ", "ण", "त", "थ", "द", "ध", "न"],
                ["प", "फ", "ब", "भ", "म", "य", "र", "ल", "व"],
                ["श", "ष", "स", "ह", "क्ष", "त्र", "ज्ञ", "्"],
            ]
            let upper: [[String]] = [
                ["ा", "ि", "ी", "ु", "ू", "ृ", "े", "ै", "ो", "ौ"],
                ["अ", "आ", "इ", "ई", "उ", "ऊ", "ए", "ऐ", "ओ", "औ"],
                ["ऋ", "ं", "ँ", "ः", "र्", "्र", "श्र", "ॐ", "ऽ"],
                ["द्य", "द्व", "द्ध", "त्त", "रु", "रू", "र्‍", "॥"],
            ]
            let rows = isShifted ? upper : lower
            return rows.enumerated().map { index, row in
                var keys = row.map { output in
                    KeySpec(title: output, kind: .direct(output), isModifier: false)
                }
                if index == rows.count - 1 {
                    keys.insert(KeySpec(title: "⇧", kind: .shift, isModifier: true), at: 0)
                    keys.append(KeySpec(title: "⌫", kind: .backspace, isModifier: true))
                }
                return keys
            }
        }
    }

    private func characterKey(_ value: String) -> KeySpec {
        let shifted = isShifted ? value.uppercased() : value
        return KeySpec(title: shifted, kind: .character(shifted), isModifier: false)
    }

    private func makeRow(_ keys: [KeySpec], indent: CGFloat) -> UIView {
        let container = UIView()
        let row = UIStackView()
        row.axis = .horizontal
        row.spacing = 4
        row.distribution = .fillEqually
        row.translatesAutoresizingMaskIntoConstraints = false
        container.addSubview(row)
        NSLayoutConstraint.activate([
            row.leadingAnchor.constraint(equalTo: container.leadingAnchor, constant: indent),
            row.trailingAnchor.constraint(equalTo: container.trailingAnchor, constant: -indent),
            row.topAnchor.constraint(equalTo: container.topAnchor),
            row.bottomAnchor.constraint(equalTo: container.bottomAnchor),
            container.heightAnchor.constraint(equalToConstant: 42),
        ])
        keys.forEach { row.addArrangedSubview(makeButton(for: $0)) }
        return container
    }

    private func bottomRow() -> UIView {
        let row = UIStackView()
        row.axis = .horizontal
        row.spacing = 4
        row.distribution = .fillEqually
        row.heightAnchor.constraint(equalToConstant: 42).isActive = true

        if needsGlobeKey {
            let globe = makeButton(for: KeySpec(title: "🌐", kind: .globe, isModifier: true))
            globe.accessibilityLabel = "Next keyboard"
            globeButton = globe
            inputModeSwitchHandler?(globe)
            row.addArrangedSubview(globe)
        }
        row.addArrangedSubview(makeButton(for: KeySpec(title: "ने/ABC", kind: .mode, isModifier: true)))
        row.addArrangedSubview(makeButton(for: KeySpec(title: ",", kind: .delimiter(","), isModifier: true)))
        row.addArrangedSubview(makeButton(for: KeySpec(title: "space", kind: .space, isModifier: false)))
        row.addArrangedSubview(makeButton(for: KeySpec(
            title: viewModel.mode == .english || viewModel.mode == .romanized ? "." : "।",
            kind: .punctuation,
            isModifier: true
        )))
        row.addArrangedSubview(makeButton(for: KeySpec(title: "↵", kind: .enter, isModifier: true)))
        return row
    }

    private func makeButton(for key: KeySpec) -> UIButton {
        let button = UIButton(type: .system)
        button.setTitle(key.title, for: .normal)
        button.setTitleColor(ink, for: .normal)
        button.titleLabel?.font = .systemFont(
            ofSize: key.title.count > 2 ? 15 : 19,
            weight: key.isModifier ? .medium : .regular
        )
        button.titleLabel?.minimumScaleFactor = 0.65
        button.titleLabel?.adjustsFontSizeToFitWidth = true
        button.backgroundColor = key.isModifier ? modifier : .white
        button.layer.cornerRadius = 6
        button.layer.shadowColor = ink.withAlphaComponent(0.14).cgColor
        button.layer.shadowOpacity = 1
        button.layer.shadowRadius = 1
        button.layer.shadowOffset = CGSize(width: 0, height: 1)
        button.accessibilityLabel = key.title == "⌫" ? "Delete" : key.title
        if case .globe = key.kind {
            // Touches belong to handleInputModeList(from:with:), attached by the controller.
            return button
        }
        button.addAction(UIAction { [weak self, weak button] _ in
            guard let self, let button else { return }
            self.perform(key.kind, sender: button)
        }, for: .touchUpInside)
        return button
    }

    private func perform(_ action: KeyAction, sender: UIButton) {
        switch action {
        case .character(let value):
            switch viewModel.mode {
            case .bakaman:
                if let key = value.first { viewModel.handleHardwareAsciiKey(key) }
            case .romanized, .english:
                viewModel.handleLatinKeyInput(value)
            case .directAlphabet:
                viewModel.handleDevanagariKeyOutput(value)
            }
            if isShifted { isShifted = false }
        case .direct(let value):
            viewModel.handleDevanagariKeyOutput(value)
            if isShifted { isShifted = false }
        case .shift:
            isShifted.toggle()
            render()
        case .backspace:
            viewModel.handleBackspace()
        case .mode:
            isShifted = false
            viewModel.cycleInputMode()
        case .space:
            viewModel.handleDelimiter(" ")
        case .delimiter(let value):
            viewModel.handleDelimiter(value)
        case .punctuation:
            viewModel.handleDelimiter(viewModel.mode == .english || viewModel.mode == .romanized ? "." : "।")
        case .enter:
            viewModel.handleDelimiter("\n")
        case .globe:
            break
        }
        sender.isHighlighted = false
    }
}

private struct KeySpec {
    let title: String
    let kind: KeyAction
    let isModifier: Bool
}

private enum KeyAction {
    case character(String)
    case direct(String)
    case shift
    case backspace
    case mode
    case space
    case delimiter(String)
    case punctuation
    case enter
    case globe
}
