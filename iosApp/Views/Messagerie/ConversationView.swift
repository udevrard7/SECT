//
//  ConversationView.swift
//  SECT iOS
//

import SwiftUI
import shared

struct ConversationView: View {
    let conversationId: String
    @StateObject var viewModel: MessagerieViewModelWrapper
    @EnvironmentObject var router: AppRouter
    @EnvironmentObject var alertManager: AlertManager
    
    @State private var messageText = ""
    @State private var showReactionPicker = false
    @State private var showReactionForMessage: String? = nil
    @State private var replyingToMessage: Message? = nil
    @State private var editingMessage: Message? = nil
    @State private var editText = ""
    
    @FocusState private var isInputFocused: Bool
    
    var body: some View {
        let conversation = viewModel.currentConversation
        let messages = viewModel.messages
        
        VStack(spacing: 0) {
            // Messages list
            ScrollViewReader { proxy in
                ScrollView {
                    LazyVStack(spacing: 8) {
                        // Load more at top
                        if viewModel.hasMoreMessages && !viewModel.isLoadingMessages {
                            ProgressView()
                                .frame(maxWidth: .infinity)
                                .padding(.top, 8)
                                .onAppear { viewModel.loadMoreMessages() }
                        }
                        
                        ForEach(messages) { message in
                            MessageBubble(
                                message: message,
                                onReply: { replyingToMessage = $0 },
                                onEdit: { editingMessage = $0; editText = $0.contenu },
                                onDelete: { viewModel.deleteMessage($0.id) },
                                onReact: { showReactionPicker = true; showReactionForMessage = $0.id },
                                onSignal: { /* Show signal dialog */ }
                            )
                            .id(message.id)
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.top, 8)
                    
                    // Scroll to bottom on new messages
                    .onChange(of: viewModel.messages.count) { _ in
                        if let last = viewModel.messages.last {
                            withAnimation(.easeOut(duration: 0.3)) {
                                proxy.scrollTo(last.id, anchor: .bottom)
                            }
                        }
                    }
                    .onAppear {
                        if let last = viewModel.messages.last {
                            proxy.scrollTo(last.id, anchor: .bottom)
                        }
                    }
                }
            }
            
            // Reply preview
            if let replyingTo = replyingToMessage {
                ReplyPreview(
                    message: replyingTo,
                    onDismiss: { replyingToMessage = nil },
                    palette: Color.sectColors()
                )
            }
            
            // Edit preview
            if let editing = editingMessage {
                EditPreview(
                    message: editing,
                    editText: $editText,
                    onSave: { viewModel.editMessage(editing.id, editText); editingMessage = nil; editText = "" },
                    onCancel: { editingMessage = nil; editText = "" },
                    palette: Color.sectColors()
                )
            }
            
            // Input bar
            MessageInputBar(
                messageText: $messageText,
                onSend: { text in
                    viewModel.sendMessage(viewModel.currentConversationId ?? "", text, replyToId: replyingToMessage?.id)
                    replyingToMessage = nil
                },
                onAttach: { /* Open file picker */ },
                onVoice: { /* Start voice recording */ },
                onEmoji: { showReactionPicker = true },
                replyingTo: replyingToMessage,
                palette: Color.sectColors()
            )
            
            // Reaction picker overlay
            if showReactionPicker {
                ReactionPicker(
                    messageId: showReactionForMessage!,
                    onEmojiSelect: { emoji in
                        viewModel.toggleReaction(showReactionForMessage!, emoji)
                        showReactionPicker = false
                        showReactionForMessage = nil
                    },
                    onDismiss: { showReactionPicker = false; showReactionForMessage = nil },
                    palette: Color.sectColors()
                )
            }
        }
        .navigationTitle(conversation?.displayName ?? "Conversation")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .navigationBarLeading) {
                Button(action: { }) {
                    HStack(spacing: 8) {
                        Circle()
                            .fill(Color.sectPrimary.opacity(0.15))
                            .frame(width: 36, height: 36)
                            .overlay(
                                Image(systemName: "person.fill")
                                    .foregroundColor(.sectPrimary)
                            )
                        VStack(alignment: .leading, spacing: 2) {
                            Text(conversation?.displayName ?? "Conversation")
                                .font(.headline)
                            Text("En ligne")
                                .font(.caption)
                                .foregroundColor(.sectSuccess)
                        }
                    }
                    .buttonStyle(PlainButtonStyle())
                }
                ToolbarItem(placement: .navigationBarTrailing) {
                    Menu {
                        Button("Appeler") { }
                        Button("Vider la conversation") { }
                        Button("Quitter", role: .destructive) { }
                    } label: {
                        Image(systemName: "ellipsis")
                    }
                }
            }
        }
        .onAppear {
            viewModel.openConversation(conversationId)
        }
        .onDisappear {
            viewModel.openConversation("") // Close
        }
    }
}

// MARK: - Message Bubble

struct MessageBubble: View {
    let message: Message
    let onReply: (Message) -> Unit
    let onEdit: (Message) -> Unit
    let onDelete: () -> Unit
    let onReact: () -> Unit
    let onSignal: () -> Unit
    
    var body: some View {
        let isOwn = message.isOwn
        let bubbleColor = isOwn ? Color.sectPrimary : Color.sectSurfaceVariant
        let textColor = isOwn ? Color.sectOnPrimary : Color.sectOnSurface
        let timeColor = isOwn ? Color.sectOnPrimary.opacity(0.7) : Color.sectOnSurfaceVariant
        
        HStack(alignment: .bottom, spacing: 8) {
            if !isOwn {
                Spacer(minLength: 50)
            }
            
            VStack(alignment: isOwn ? .trailing : .leading, spacing: 4) {
                // Reply preview
                if let replyTo = message.replyToId {
                    // TODO: Fetch replied message preview
                }
                
                // Bubble
                VStack(alignment: isOwn ? .trailing : .leading, spacing: 4) {
                    // Sender name (for groups)
                    if !isOwn && message.type != .system {
                        // Text(message.expediteur?.name ?? "Inconnu")
                        //     .font(.caption)
                        //     .foregroundColor(.secondary)
                    }
                    
                    // Content
                    Group {
                        switch message.type {
                        case .image:
                            // AsyncImage
                            RoundedRectangle(cornerRadius: 12)
                                .fill(Color.sectSurfaceVariant)
                                .frame(width: 200, height: 200)
                                .overlay(Image(systemName: "photo").font(.largeTitle).foregroundColor(.secondary))
                        case .file:
                            HStack(spacing: 8) {
                                Image(systemName: "doc.fill")
                                    .font(.title2)
                                    .foregroundColor(.sectPrimary)
                                VStack(alignment: .leading) {
                                    Text(message.attachmentName ?? "Fichier")
                                        .font(.body)
                                    Text("\((message.attachmentSize ?? 0) / 1024) KB")
                                        .font(.caption)
                                        .foregroundColor(.secondary)
                                }
                            }
                            .padding(12)
                            .background(Color.sectSurfaceVariant)
                            .cornerRadius(12)
                        default:
                            Text(message.contenu)
                                .font(.body)
                                .foregroundColor(isOwn ? .sectOnPrimary : .sectOnSurface)
                        }
                    }
                    
                    // Attachment preview
                    if let attachmentUrl = message.attachmentUrl {
                        // Preview
                    }
                    
                    // Footer: time + reactions
                    HStack(spacing: 8) {
                        Text(message.displayTime)
                            .font(.caption2)
                            .foregroundColor(isOwn ? .sectOnPrimary.opacity(0.7) : .sectOnSurfaceVariant)
                        
                        // Reactions
                        ForEach(message.reactions.sorted(by: { $0.key < $1.key }), id: \.key) { emoji, users in
                            HStack(spacing: 2) {
                                Text(emoji)
                                    .font(.caption)
                                Text("\(users.count)")
                                    .font(.caption2)
                                    .foregroundColor(.secondary)
                            }
                            .padding(.horizontal, 6)
                            .padding(.vertical, 2)
                            .background(Color.sectSurfaceVariant)
                            .clipShape(Capsule())
                            .onTapGesture {
                                // Toggle reaction
                            }
                        }
                        
                        // Add reaction button
                        Button(action: { /* show picker */ }) {
                            Image(systemName: "face.smiling")
                                .font(.caption)
                                .foregroundColor(.secondary)
                        }
                    }
                }
            }
            .padding(12)
            .background(isOwn ? Color.sectPrimary : Color.sectSurfaceVariant)
            .foregroundColor(isOwn ? .sectOnPrimary : .sectOnSurface)
            .clipShape(
                .rect(
                    topLeadingRadius: 16,
                    bottomLeadingRadius: isOwn ? 16 : 4,
                    bottomTrailingRadius: isOwn ? 4 : 16,
                    topTrailingRadius: 16
                )
            )
            .frame(maxWidth: UIScreen.main.bounds.width * 0.75, alignment: isOwn ? .trailing : .leading)
            .contextMenu {
                if message.isOwn {
                    Button("Répondre") { /* reply */ }
                    Button("Modifier") { /* edit */ }
                    Button("Supprimer", role: .destructive) { /* delete */ }
                } else {
                    Button("Répondre") { /* reply */ }
                    Button("Réagir") { /* react */ }
                    Button("Signaler", role: .destructive) { /* signal */ }
                }
            }
            
            if isOwn {
                Spacer(minLength: 50)
            }
        }
    }
}

// MARK: - Reply/Edit Previews

struct ReplyPreview: View {
    let message: Message
    let onDismiss: () -> Unit
    
    var body: some View {
        HStack {
            VStack(alignment: .leading, spacing: 2) {
                Text("Réponse à")
                    .font(.caption)
                    .foregroundColor(.secondary)
                Text(message.contenu)
                    .font(.subheadline)
                    .lineLimit(1)
            }
            Spacer()
            Button(action: onDismiss) {
                Image(systemName: "xmark.circle.fill")
                    .foregroundColor(.secondary)
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 8)
        .background(Color.sectPrimaryContainer)
    }
}

struct EditPreview: View {
    let message: Message
    @Binding var editText: String
    let onSave: () -> Unit
    let onCancel: () -> Unit
    
    var body: some View {
        HStack {
            TextField("Modifier", text: $editText, axis: .horizontal)
                .textFieldStyle(.roundedBorder)
                .onSubmit(onSave)
            
            Button("Annuler", action: onCancel)
                .foregroundColor(.red)
            Button("Enregistrer", action: onSave)
                .disabled(editText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
        }
        .padding(12)
        .background(Color.sectWarning.opacity(0.1))
    }
}

// MARK: - Message Input Bar

struct MessageInputBar: View {
    @Binding var messageText: String
    let onSend: (String) -> Unit
    let onAttach: () -> Unit
    let onVoice: () -> Unit
    let onEmoji: () -> Unit
    let replyingTo: Message?
    
    var body: some View {
        VStack(spacing: 0) {
            if let reply = replyingTo {
                ReplyPreview(message: reply, onDismiss: { /* clear reply */ })
            }
            
            HStack(spacing: 8) {
                Button(action: onAttach) {
                    Image(systemName: "paperclip")
                        .font(.system(size: 22))
                        .foregroundColor(.sectOnSurfaceVariant)
                }
                
                TextField("Message", text: $messageText, axis: .vertical)
                    .textFieldStyle(.plain)
                    .font(.body)
                    .lineLimit(1...5)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 8)
                    .background(Color.sectSurface)
                    .cornerRadius(20)
                
                Button(action: onEmoji) {
                    Image(systemName: "face.smiling")
                        .font(.system(size: 22))
                        .foregroundColor(.sectOnSurfaceVariant)
                }
                
                Button(action: { if !messageText.isEmpty { onSend(messageText); messageText = "" } }) {
                    Image(systemName: "arrow.up.circle.fill")
                        .font(.system(size: 28))
                        .foregroundColor(messageText.isEmpty ? .gray : .sectPrimary)
                }
                
                Button(action: onVoice) {
                    Image(systemName: "mic.fill")
                        .font(.system(size: 22))
                        .foregroundColor(.sectOnSurfaceVariant)
                }
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 8)
            .background(Color.sectSurface)
        }
    }
}

// MARK: - Reaction Picker

struct ReactionPicker: View {
    let messageId: String
    let onEmojiSelect: (String) -> Unit
    let onDismiss: () -> Unit
    
    private let emojis = ["👍", "❤️", "😂", "😮", "😢", "😡", "🙏", "🎉"]
    
    var body: some View {
        VStack {
            Spacer()
            
            HStack(spacing: 12) {
                ForEach(emojis, id: \.self) { emoji in
                    Button(action: { onEmojiSelect(emoji) }) {
                        Text(emoji)
                            .font(.system(size: 32))
                    }
                    .buttonStyle(PlainButtonStyle())
                }
            }
            .padding(20)
            .background(Color.sectSurface)
            .cornerRadius(20)
            .shadow(radius: 20)
            .padding(.horizontal, 20)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(Color.black.opacity(0.3))
        .onTapGesture { onDismiss() }
    }
}