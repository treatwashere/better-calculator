import SwiftUI
import UIKit

/// UITextView wrapper that solves `expression =` lines as you type and shows answers in orange.
struct MathNoteTextView: UIViewRepresentable {
    @Binding var text: String
    var focusOnAppear = false

    func makeCoordinator() -> Coordinator { Coordinator(self) }

    func makeUIView(context: Context) -> UITextView {
        let textView = UITextView()
        textView.delegate = context.coordinator
        textView.backgroundColor = .clear
        textView.font = Coordinator.bodyFont
        textView.textColor = .label
        textView.tintColor = .calcOrange
        textView.textContainerInset = UIEdgeInsets(top: 12, left: 14, bottom: 80, right: 14)
        textView.alwaysBounceVertical = true
        textView.keyboardDismissMode = .interactive
        textView.autocorrectionType = .no
        textView.smartDashesType = .no
        textView.smartQuotesType = .no
        textView.smartInsertDeleteType = .no
        textView.inputAccessoryView = context.coordinator.makeAccessoryBar(for: textView)
        context.coordinator.load(text, into: textView)
        if focusOnAppear {
            DispatchQueue.main.async { textView.becomeFirstResponder() }
        }
        return textView
    }

    func updateUIView(_ textView: UITextView, context: Context) {
        context.coordinator.parent = self
        if textView.text != text && textView.markedTextRange == nil {
            context.coordinator.load(text, into: textView)
        }
    }

    final class Coordinator: NSObject, UITextViewDelegate {
        static let bodyFont = UIFont.systemFont(ofSize: 20, weight: .regular)
        static let titleFont = UIFont.systemFont(ofSize: 28, weight: .bold)
        static let resultFont = UIFont.systemFont(ofSize: 20, weight: .semibold)
        static let accessorySymbols = ["+", "−", "×", "÷", "=", "(", ")", "^", "√", "%", "π"]

        var parent: MathNoteTextView
        private var resultCount = 0

        init(_ parent: MathNoteTextView) {
            self.parent = parent
        }

        func load(_ text: String, into textView: UITextView) {
            let output = MathNoteProcessor.process(text, cursor: nil)
            textView.text = output.text
            resultCount = output.resultRanges.count
            style(textView, results: output.resultRanges)
            if output.text != text {
                DispatchQueue.main.async { self.parent.text = output.text }
            }
        }

        func textViewDidChange(_ textView: UITextView) {
            guard textView.markedTextRange == nil else { return }
            let cursor = textView.selectedRange.location
            let output = MathNoteProcessor.process(textView.text, cursor: cursor)
            if output.text != textView.text {
                textView.text = output.text
            }
            if output.resultRanges.count > resultCount {
                Haptics.impact(.soft, intensity: 0.8)
            }
            resultCount = output.resultRanges.count
            style(textView, results: output.resultRanges)
            textView.selectedRange = NSRange(location: output.cursor, length: 0)
            parent.text = output.text
        }

        private func style(_ textView: UITextView, results: [NSRange]) {
            let storage = textView.textStorage
            let full = NSRange(location: 0, length: storage.length)
            let selection = textView.selectedRange
            storage.beginEditing()
            storage.setAttributes([.font: Self.bodyFont, .foregroundColor: UIColor.label], range: full)
            let firstLine = (textView.text as NSString).lineRange(for: NSRange(location: 0, length: 0))
            if firstLine.length > 0 {
                storage.addAttribute(.font, value: Self.titleFont, range: firstLine)
            }
            for range in results where NSMaxRange(range) <= storage.length {
                storage.addAttributes([.foregroundColor: UIColor.calcOrange, .font: Self.resultFont], range: range)
            }
            storage.endEditing()
            textView.selectedRange = selection
            textView.typingAttributes = [.font: Self.bodyFont, .foregroundColor: UIColor.label]
        }

        /// A row of maths symbols above the keyboard.
        func makeAccessoryBar(for textView: UITextView) -> UIView {
            let bar = UIInputView(frame: CGRect(x: 0, y: 0, width: 320, height: 50), inputViewStyle: .keyboard)
            bar.autoresizingMask = .flexibleWidth

            let scroll = UIScrollView()
            scroll.showsHorizontalScrollIndicator = false
            scroll.translatesAutoresizingMaskIntoConstraints = false
            bar.addSubview(scroll)

            let stack = UIStackView()
            stack.axis = .horizontal
            stack.spacing = 8
            stack.translatesAutoresizingMaskIntoConstraints = false
            scroll.addSubview(stack)

            NSLayoutConstraint.activate([
                scroll.leadingAnchor.constraint(equalTo: bar.leadingAnchor),
                scroll.trailingAnchor.constraint(equalTo: bar.trailingAnchor),
                scroll.topAnchor.constraint(equalTo: bar.topAnchor),
                scroll.bottomAnchor.constraint(equalTo: bar.bottomAnchor),
                stack.leadingAnchor.constraint(equalTo: scroll.contentLayoutGuide.leadingAnchor, constant: 10),
                stack.trailingAnchor.constraint(equalTo: scroll.contentLayoutGuide.trailingAnchor, constant: -10),
                stack.topAnchor.constraint(equalTo: scroll.contentLayoutGuide.topAnchor, constant: 7),
                stack.bottomAnchor.constraint(equalTo: scroll.contentLayoutGuide.bottomAnchor, constant: -7),
                stack.heightAnchor.constraint(equalTo: scroll.frameLayoutGuide.heightAnchor, constant: -14),
            ])

            for symbol in Self.accessorySymbols {
                var config: UIButton.Configuration = symbol == "=" ? .filled() : .gray()
                config.title = symbol
                config.cornerStyle = .capsule
                config.baseForegroundColor = symbol == "=" ? .white : .label
                if symbol == "=" { config.baseBackgroundColor = .calcOrange }
                config.contentInsets = NSDirectionalEdgeInsets(top: 4, leading: 14, bottom: 4, trailing: 14)
                config.titleTextAttributesTransformer = UIConfigurationTextAttributesTransformer { attributes in
                    var updated = attributes
                    updated.font = UIFont.systemFont(ofSize: 19, weight: .medium)
                    return updated
                }
                let button = UIButton(configuration: config)
                button.addAction(UIAction { [weak textView] _ in
                    Haptics.impact(.light)
                    textView?.insertText(symbol)
                }, for: .primaryActionTriggered)
                button.widthAnchor.constraint(greaterThanOrEqualToConstant: 46).isActive = true
                button.accessibilityLabel = symbol
                stack.addArrangedSubview(button)
            }
            return bar
        }
    }
}
