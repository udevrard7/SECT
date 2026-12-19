//
//  SectTextField.swift
//  SECT iOS
//

import SwiftUI

// MARK: - SectTextField

struct SectTextField: View {
    let title: String?
    let placeholder: String
    @Binding var text: String
    var leadingIcon: Image? = nil
    var trailingIcon: Image? = nil
    var helperText: String? = nil
    var errorText: String? = nil
    var isSecure: Bool = false
    var keyboardType: UIKeyboardType = .default
    var textContentType: UITextContentType? = nil
    var autocapitalization: TextInputAutocapitalization = .sentences
    var submitLabel: SubmitLabel = .done
    var onSubmit: (() -> Void)? = nil
    var onChange: ((String) -> Void)? = nil
    var maxLength: Int? = nil
    var showsCharacterCount: Bool = false
    var isEnabled: Bool = true
    var showsClearButton: Bool = true
    
    @State private var isSecureVisible = false
    @FocusState private var isFocused: Bool
    @Environment(\.colorScheme) var colorScheme
    
    private var palette: Color {
        Color.sectColors()
    }
    
    private var hasError: Bool {
        errorText != nil && !errorText!.isEmpty
    }
    
    private var containerColor: Color {
        if hasError { return Color.sectErrorContainer }
        return Color.sectSurface
    }
    
    private var borderColor: Color {
        if hasError { return Color.sectError }
        if isFocused { return Color.sectPrimary }
        if isEnabled { return Color.sectOutline }
        return Color.sectOutlineVariant
    }
    
    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            if let title = title {
                Text(title)
                    .font(.sectInputLabel)
                    .foregroundColor(Color.sectOnSurface)
            }
            
            ZStack(alignment: .trailing) {
                Group {
                    if isSecure && !isSecureVisible {
                        SecureField(placeholder, text: $text)
                    } else {
                        TextField(placeholder, text: $text)
                    }
                }
                .font(.sectInputValue)
                .foregroundColor(Color.sectOnSurface)
                .keyboardType(keyboardType)
                .textContentType(textContentType)
                .autocapitalization(autocapitalization)
                .submitLabel(submitLabel)
                .onSubmit {
                    onSubmit?()
                }
                .onChange(of: text) { newValue in
                    if let maxLength = maxLength, newValue.count > maxLength {
                        text = String(newValue.prefix(maxLength))
                    }
                    onChange?(newValue)
                }
                .focused($isFocused)
                .disabled(!isEnabled)
                .padding(.horizontal, 16)
                .padding(.vertical, 14)
                .background(containerColor)
                .overlay(
                    RoundedRectangle(cornerRadius: 12)
                        .stroke(borderColor, lineWidth: isFocused || hasError ? 2 : 1)
                )
                .clipShape(RoundedRectangle(cornerRadius: 12))
                
                // Leading icon
                if let leadingIcon = leadingIcon {
                    HStack {
                        leadingIcon
                            .foregroundColor(Color.sectOnSurfaceVariant)
                            .padding(.leading, 16)
                        Spacer()
                    }
                }
                
                // Trailing icons
                HStack(spacing: 8) {
                    // Character count
                    if showsCharacterCount, let maxLength = maxLength {
                        Text("\(text.count)/\(maxLength)")
                            .font(.caption2)
                            .foregroundColor(Color.sectOnSurfaceVariant)
                            .padding(.trailing, 8)
                    }
                    
                    // Clear button
                    if showsClearButton && !text.isEmpty && isEnabled && !isFocused {
                        Button(action: { text = "" }) {
                            Image(systemName: "xmark.circle.fill")
                                .foregroundColor(Color.sectOnSurfaceVariant)
                                .font(.system(size: 20))
                        }
                        .padding(.trailing, 12)
                    }
                    
                    // Visibility toggle
                    if isSecure {
                        Button(action: { isSecureVisible.toggle() }) {
                            Image(systemName: isSecureVisible ? "eye.slash.fill" : "eye.fill")
                                .foregroundColor(Color.sectOnSurfaceVariant)
                                .font(.system(size: 20))
                        }
                        .padding(.trailing, 12)
                    }
                    
                    // Custom trailing icon
                    if let trailingIcon = trailingIcon {
                        trailingIcon
                            .foregroundColor(Color.sectOnSurfaceVariant)
                            .padding(.trailing, 12)
                    }
                }
            }
        }
        .padding(.horizontal, 4)
        
        // Helper / Error text
        if let helperText = helperText, !hasError {
            Text(helperText)
                .font(.caption)
                .foregroundColor(Color.sectOnSurfaceVariant)
                .padding(.leading, 4)
        } else if let errorText = errorText {
            Text(errorText)
                .font(.caption)
                .foregroundColor(Color.sectError)
                .padding(.leading, 4)
        }
    }
}

// MARK: - SectPasswordField

struct SectPasswordField: View {
    let title: String
    let placeholder: String
    @Binding var text: String
    var helperText: String? = nil
    var errorText: String? = nil
    var isEnabled: Bool = true
    
    var body: some View {
        SectTextField(
            title: title,
            placeholder: placeholder,
            text: $text,
            leadingIcon: Image(systemName: "lock.fill"),
            helperText: helperText,
            errorText: errorText,
            isSecure: true,
            isEnabled: isEnabled,
            textContentType: .password,
            submitLabel: .done
        )
    }
}

// MARK: - SectEmailField

struct SectEmailField: View {
    let title: String
    let placeholder: String
    @Binding var text: String
    var helperText: String? = nil
    var errorText: String? = nil
    var isEnabled: Bool = true
    
    var body: some View {
        SectTextField(
            title: title,
            placeholder: placeholder,
            text: $text,
            leadingIcon: Image(systemName: "envelope.fill"),
            helperText: helperText,
            errorText: errorText,
            isEnabled: isEnabled,
            keyboardType: .emailAddress,
            textContentType: .emailAddress,
            autocapitalization: .never,
            submitLabel: .next
        )
    }
}

// MARK: - SectSearchField

struct SectSearchField: View {
    let placeholder: String
    @Binding var text: String
    var onSearch: (() -> Void)? = nil
    var isEnabled: Bool = true
    
    var body: some View {
        SectTextField(
            title: nil,
            placeholder: placeholder,
            text: $text,
            leadingIcon: Image(systemName: "magnifyingglass"),
            isEnabled: isEnabled,
            submitLabel: .search,
            onSubmit: onSearch,
            showsClearButton: true
        )
    }
}

// MARK: - SectTextArea

struct SectTextArea: View {
    let title: String?
    let placeholder: String?
    @Binding var text: String
    var helperText: String? = nil
    var errorText: String? = nil
    var minLines: Int = 4
    var maxLines: Int = 10
    var isEnabled: Bool = true
    
    @State private var dynamicHeight: CGFloat = 100
    @FocusState private var isFocused: Bool
    @Environment(\.colorScheme) var colorScheme
    
    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            if let title = title {
                Text(title)
                    .font(.sectInputLabel)
                    .foregroundColor(Color.sectOnSurface)
            }
            
            ZStack(alignment: .topLeading) {
                RoundedRectangle(cornerRadius: 12)
                    .fill(Color.sectSurface)
                    .overlay(
                        RoundedRectangle(cornerRadius: 12)
                            .stroke(
                                errorText != nil ? Color.sectError :
                                isFocused ? Color.sectPrimary : Color.sectOutline,
                                lineWidth: isFocused || errorText != nil ? 2 : 1
                            )
                    )
                
                if text.isEmpty, let placeholder = placeholder {
                    Text(placeholder)
                        .foregroundColor(Color.sectOnSurfaceVariant.opacity(0.6))
                        .padding(.horizontal, 16)
                        .padding(.vertical, 14)
                        .allowsHitTesting(false)
                }
                
                TextEditor(text: $text)
                    .font(.sectInputValue)
                    .foregroundColor(Color.sectOnSurface)
                    .scrollContentBackground(.hidden)
                    .background(Color.clear)
                    .frame(minHeight: dynamicHeight)
                    .focused($isFocused)
                    .disabled(!isEnabled)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 10)
                    .onChange(of: text) { _ in
                        // Update dynamic height
                    }
            }
            .frame(minHeight: dynamicHeight)
            
            if let helperText = helperText, errorText == nil {
                Text(helperText)
                    .font(.caption)
                    .foregroundColor(Color.sectOnSurfaceVariant)
                    .padding(.leading, 4)
            } else if let errorText = errorText {
                Text(errorText)
                    .font(.caption)
                    .foregroundColor(Color.sectError)
                    .padding(.leading, 4)
            }
        }
        .padding(.horizontal, 4)
    }
}

// MARK: - SectFormField

struct SectFormField<Content: View>: View {
    let label: String
    var required: Bool = false
    var helperText: String? = nil
    var errorText: String? = nil
    let content: Content
    
    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack(alignment: .center) {
                Text(label + (required ? " *" : ""))
                    .font(.sectInputLabel)
                    .foregroundColor(Color.sectOnSurface)
                
                if let helperText = helperText {
                    Spacer()
                    Text(helperText)
                        .font(.caption)
                        .foregroundColor(Color.sectOnSurfaceVariant)
                }
            }
            
            content
            
            if let errorText = errorText {
                Text(errorText)
                    .font(.caption)
                    .foregroundColor(Color.sectError)
                    .padding(.leading, 4)
            }
        }
    }
}

// MARK: - Empty Modifier

struct EmptyModifier: ViewModifier {
    func body(content: Content) -> some View { content }
}

typealias ViewModifier = SwiftUI.ViewModifier