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

import SwiftUI

private enum AksharPalette {
    static let parchment = Color(red: 250 / 255, green: 246 / 255, blue: 240 / 255)
    static let indigo = Color(red: 27 / 255, green: 42 / 255, blue: 74 / 255)
    static let rhododendron = Color(red: 200 / 255, green: 16 / 255, blue: 46 / 255)
    static let brass = Color(red: 224 / 255, green: 164 / 255, blue: 88 / 255)
}

struct AksharHomeView: View {
    @State private var testText = ""

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 22) {
                    hero
                    typingSandbox
                    setupCard
                    layoutCard
                    privacyCard
                    aboutCard
                }
                .padding(20)
                .frame(maxWidth: 620)
                .frame(maxWidth: .infinity)
            }
            .background(AksharPalette.parchment.ignoresSafeArea())
            .toolbar(.hidden, for: .navigationBar)
        }
        .tint(AksharPalette.rhododendron)
    }

    private var hero: some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack(spacing: 14) {
                Text("अ")
                    .font(.system(size: 38, weight: .bold, design: .serif))
                    .foregroundStyle(.white)
                    .frame(width: 68, height: 68)
                    .background(AksharPalette.indigo, in: RoundedRectangle(cornerRadius: 20))
                VStack(alignment: .leading, spacing: 4) {
                    Text("Akshar")
                        .font(.system(size: 30, weight: .bold, design: .rounded))
                        .foregroundStyle(AksharPalette.indigo)
                    Text("अक्षर · Nepali keyboard")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                }
            }
            Text("Your language. Your keyboard. Your privacy.")
                .font(.title3.weight(.semibold))
                .foregroundStyle(AksharPalette.indigo)
            Text("नेपाली र English — आफ्नै भाषामा, आफ्नै शैलीमा।")
                .font(.body)
                .foregroundStyle(.secondary)
        }
        .accessibilityElement(children: .combine)
    }

    private var typingSandbox: some View {
        VStack(alignment: .leading, spacing: 10) {
            sectionTitle("Try typing", nepali: "टाइप गरेर हेर्नुहोस्")
            TextEditor(text: $testText)
                .scrollContentBackground(.hidden)
                .font(.system(size: 18))
                .padding(8)
                .frame(minHeight: 112)
                .background(.white, in: RoundedRectangle(cornerRadius: 16))
                .overlay {
                    RoundedRectangle(cornerRadius: 16)
                        .stroke(AksharPalette.indigo.opacity(0.12), lineWidth: 1)
                }
                .accessibilityLabel("Typing test")
            Text("After enabling Akshar below, choose it from the keyboard switcher to test Nepali typing.")
                .font(.footnote)
                .foregroundStyle(.secondary)
        }
    }

    private var setupCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            sectionTitle("Enable the keyboard", nepali: "किबोर्ड सक्षम गर्नुहोस्")
            setupStep(number: "1", text: "Open Settings → General → Keyboard → Keyboards.")
            setupStep(number: "2", text: "Tap Add New Keyboard and select Akshar.")
            setupStep(number: "3", text: "Switch to Akshar with the 🌐 key while typing.")
            Label("Allow Full Access is not needed for offline typing.", systemImage: "lock.shield")
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(AksharPalette.indigo)
                .padding(.top, 4)
        }
        .padding(16)
        .background(.white.opacity(0.8), in: RoundedRectangle(cornerRadius: 20))
    }

    private var layoutCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            sectionTitle("Four ways to type", nepali: "टाइप गर्ने चार तरिका")
            layoutRow("बकमान", detail: "Traditional Nepali key layout", symbol: "keyboard")
            layoutRow("Romanized", detail: "Type “namaste” → “नमस्ते”", symbol: "character.cursor.ibeam")
            layoutRow("कखग", detail: "Direct Nepali alphabet", symbol: "textformat")
            layoutRow("English", detail: "QWERTY with offline suggestions", symbol: "globe")
        }
        .padding(16)
        .background(.white.opacity(0.8), in: RoundedRectangle(cornerRadius: 20))
    }

    private var privacyCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            sectionTitle("Private by design", nepali: "गोपनीयता हाम्रो प्राथमिकता")
            Text("Core typing runs on-device. Akshar has no ads, analytics, or network access in the keyboard extension. Your typed text is not collected.")
                .font(.subheadline)
                .foregroundStyle(.secondary)
            Label("Full Access stays off by default", systemImage: "checkmark.shield.fill")
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(AksharPalette.indigo)
        }
        .padding(16)
        .background(AksharPalette.brass.opacity(0.16), in: RoundedRectangle(cornerRadius: 20))
    }

    private var aboutCard: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text("Akshar is free and open source.")
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(AksharPalette.indigo)
            Text("Built for Nepali typing with respect for your language and your privacy.")
                .font(.footnote)
                .foregroundStyle(.secondary)
        }
        .padding(.horizontal, 4)
        .padding(.bottom, 12)
    }

    private func sectionTitle(_ title: String, nepali: String) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(title)
                .font(.headline)
                .foregroundStyle(AksharPalette.indigo)
            Text(nepali)
                .font(.subheadline)
                .foregroundStyle(.secondary)
        }
    }

    private func setupStep(number: String, text: String) -> some View {
        HStack(alignment: .top, spacing: 10) {
            Text(number)
                .font(.caption.weight(.bold))
                .foregroundStyle(.white)
                .frame(width: 24, height: 24)
                .background(AksharPalette.rhododendron, in: Circle())
            Text(text)
                .font(.subheadline)
                .foregroundStyle(AksharPalette.indigo)
        }
    }

    private func layoutRow(_ title: String, detail: String, symbol: String) -> some View {
        HStack(spacing: 12) {
            Image(systemName: symbol)
                .font(.system(size: 17, weight: .medium))
                .foregroundStyle(AksharPalette.rhododendron)
                .frame(width: 28)
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(AksharPalette.indigo)
                Text(detail)
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
            Spacer(minLength: 0)
        }
    }
}
