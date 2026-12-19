//
//  CorrectionDetailView.swift
//  SECT iOS
//

import SwiftUI
import shared

struct CorrectionDetailView: View {
    let sessionId: String
    @StateObject var viewModel: CorrectionDetailViewModelWrapper
    @EnvironmentObject var router: AppRouter
    @EnvironmentObject var alertManager: AlertManager
    
    @State private var showFinalizeConfirm = false
    @State private var showReturnConfirm = false
    
    var body: some View {
        let uiState = viewModel.uiState
        
        ScrollView {
            LazyVStack(spacing: 20, pinnedViews: .sectionHeaders) {
                if let state = (uiState as? CorrectionDetailUiState.Success) {
                    let session = state.session
                    let questions = state.questions
                    let currentIndex = state.currentQuestionIndex
                    let grades = state.grades
                    
                    if questions.isEmpty {
                        Text("Aucune question à corriger")
                            .foregroundColor(.secondary)
                            .frame(maxWidth: .infinity, maxHeight: .infinity)
                    } else {
                        let currentQuestion = questions[currentIndex]
                        let currentGrade = grades[currentQuestion.id]
                        
                        VStack(spacing: 0) {
                            // Header
                            HeaderView(
                                session: session,
                                currentQuestion: currentQuestion,
                                currentIndex: currentIndex,
                                total: questions.count,
                                gradedCount: grades.count { $0.value.score != nil },
                                onAiGrade: { viewModel.requestAiGrade(currentQuestion.id) },
                                onFinalize: { showFinalizeConfirm = true },
                                onReturn: { showReturnConfirm = true },
                                isSaving: state.isSaving,
                                isFinalizing: state.isFinalizing
                            )
                            
                            // Question content
                            ScrollView {
                                VStack(spacing: 20) {
                                    QuestionHeaderCard(
                                        question: currentQuestion,
                                        index: currentIndex,
                                        grade: grades[currentQuestion.id],
                                        palette: Color.sectColors()
                                    )
                                    
                                    StudentAnswerCard(
                                        answer: currentQuestion.reponseEtudiant,
                                        type: currentQuestion.type,
                                        palette: Color.sectColors()
                                    )
                                    
                                    CorrectAnswerCard(
                                        correctAnswer: currentQuestion.reponseCorrecte,
                                        bareme: currentQuestion.bareme,
                                        palette: Color.sectColors()
                                    )
                                    
                                    GradeInputCard(
                                        question: currentQuestion,
                                        grade: grades[currentQuestion.id],
                                        onScoreChange: { viewModel.setGrade(currentQuestion.id, $0, grades[currentQuestion.id]?.commentaire) },
                                        onCommentChange: { viewModel.setGrade(currentQuestion.id, grades[currentQuestion.id]?.score, $0) },
                                        onSave: { viewModel.saveGrade(currentQuestion.id) },
                                        onAiGrade: { viewModel.requestAiGrade(currentQuestion.id) },
                                        isSaving: state.isSaving,
                                        palette: Color.sectColors()
                                    )
                                    
                                    QuestionThumbnails(
                                        questions: questions,
                                        currentIndex: currentIndex,
                                        graded: grades.filter { $0.value.score != nil }.map { $0.key },
                                        onTap: { viewModel.goToQuestion($0) },
                                        palette: Color.sectColors()
                                    )
                                }
                                .padding(.horizontal, 16)
                                .padding(.bottom, 100)
                            }
                            
                            // Bottom Actions
                            BottomActionsBar(
                                currentIndex: currentIndex,
                                total: questions.count,
                                onPrevious: { viewModel.previousQuestion() },
                                onNext: { viewModel.nextQuestion() },
                                onFinalize: { showFinalizeConfirm = true },
                                onReturn: { showReturnConfirm = true },
                                isFinalizing: state.isFinalizing,
                                palette: Color.sectColors()
                            )
                        }
                    }
                    
                    // Modals
                    if showFinalizeConfirm {
                        ConfirmDialog(
                            title: "Finaliser la correction",
                            message: "La correction sera marquée comme terminée et la note finale calculée. L'étudiant pourra voir son résultat.",
                            confirmText: "Finaliser",
                            confirmColor: .sectSuccess,
                            onConfirm: { viewModel.finalizeCorrection(); showFinalizeConfirm = false },
                            onCancel: { showFinalizeConfirm = false }
                        )
                    }
                    
                    if showReturnConfirm {
                        ConfirmDialog(
                            title: "Retourner la copie",
                            message: "La copie sera retournée à l'étudiant sans note finale. L'étudiant pourra la modifier et la resoumettre.",
                            confirmText: "Retourner",
                            confirmColor: .sectWarning,
                            onConfirm: { viewModel.retournerCorrection(); showReturnConfirm = false },
                            onCancel: { showReturnConfirm = false }
                        )
                    }
                }
            }
        }
        .navigationTitle("Correction")
        .navigationBarTitleDisplayMode(.inline)
        .onAppear {
            viewModel.initializeSession(sessionId: sessionId)
        }
    }
}

// MARK: - Subviews

struct HeaderView: View {
    let session: CorrectionSession
    let currentQuestion: QuestionForGrading
    let currentIndex: Int
    let total: Int
    let gradedCount: Int
    let onAiGrade: () -> Unit
    let onFinalize: () -> Unit
    let onReturn: () -> Unit
    let isSaving: Bool
    let isFinalizing: Bool
    
    var body: some View {
        VStack(spacing: 12) {
            // Progress bar
            VStack(spacing: 8) {
                HStack {
                    Text("Question \(currentIndex + 1) / \(total)")
                        .font(.headline)
                    Text("\(gradedCount) / \(total) notées")
                        .font(.subheadline)
                        .foregroundColor(.sectPrimary)
                }
                
                ProgressView(value: Double(currentIndex + 1), total: Double(total))
                    .tint(.sectPrimary)
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
            .background(Color.sectSurface)
            
            // Question header
            HStack {
                VStack(alignment: .leading, spacing: 4) {
                    Text("Q\(gradedCount + 1)")
                        .font(.title3.bold())
                        .foregroundColor(.sectPrimary)
                    Text("\(currentQuestion.type) · \(currentQuestion.bareme?.intValue ?? 0) pts")
                        .font(.subheadline)
                        .foregroundColor(.secondary)
                }
                
                Spacer()
                
                // Actions
                HStack(spacing: 8) {
                    Button(action: {}) {
                        Image(systemName: "wand.and.stars")
                            .font(.title3)
                    }
                    .buttonStyle(.bordered)
                    .tint(.sectPrimary)
                    
                    Button(action: {}) {
                        Image(systemName: "checkmark.circle.fill")
                            .font(.title3)
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(.green)
                    
                    Button(action: {}) {
                        Image(systemName: "arrow.uturn.left.circle.fill")
                            .font(.title3)
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(.orange)
                }
            }
            .padding(.horizontal, 16)
            .padding(.bottom, 8)
        }
    }
}

struct QuestionHeaderCard: View {
    let question: QuestionForGrading
    let index: Int
    let total: Int
    let grade: GradeInput?
    let palette: Color
    
    var body: some View {
        HStack {
            VStack(alignment: .leading, spacing: 4) {
                Text("Q\(index + 1) / \(total)")
                    .font(.headline.bold())
                    .foregroundColor(palette.sectPrimary)
                Text("\(question.type) · \(question.bareme?.intValue ?? 0) pts")
                    .font(.subheadline)
                    .foregroundColor(.secondary)
            }
            
            Spacer()
            
            if let score = grade?.score {
                let color = score >= (question.bareme?.doubleValue ?? 0) * 0.5 ? Color.sectSuccess : Color.sectError
                Text("\(Int(score))/\(question.bareme?.intValue ?? 0)")
                    .font(.title3.bold())
                    .foregroundColor(color)
            }
        }
        .padding(16)
        .background(Color.sectSurface)
        .clipShape(RoundedRectangle(cornerRadius: 12))
    }
}

struct StudentAnswerCard: View {
    let answer: String?
    let type: String
    let palette: Color
    
    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Réponse de l'étudiant")
                .font(.subheadline)
                .foregroundColor(.secondary)
            
            Text(answer ?? "Aucune réponse")
                .font(.body)
                .foregroundColor(.primary)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(16)
                .background(Color.sectSurfaceVariant)
                .clipShape(RoundedRectangle(cornerRadius: 12))
        }
        .padding(16)
        .background(Color.sectSurface)
        .clipShape(RoundedRectangle(cornerRadius: 16))
    }
}

struct CorrectAnswerCard: View {
    let correctAnswer: String?
    let bareme: Double?
    let palette: Color
    
    var body: some View {
        if let answer = correctAnswer {
            VStack(alignment: .leading, spacing: 8) {
                HStack {
                    Text("Réponse correcte / Grille")
                        .font(.subheadline.weight(.medium))
                        .foregroundColor(palette.sectSuccess)
                    Spacer()
                    Text("Bareme: \(Int(bareme ?? 0)) pts")
                        .font(.caption)
                        .foregroundColor(.secondary)
                }
                
                Text(answer)
                    .font(.body)
                    .foregroundColor(.primary)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
            .padding(16)
            .background(Color.sectSuccess.opacity(0.1))
            .clipShape(RoundedRectangle(cornerRadius: 12))
        }
    }
}

struct GradeInputCard: View {
    let question: QuestionForGrading
    let grade: GradeInput?
    let onScoreChange: (Double?) -> Unit
    let onCommentChange: (String?) -> Unit
    let onSave: () -> Unit
    let onAiGrade: () -> Unit
    let isSaving: Bool
    let palette: Color
    
    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            HStack {
                Text("Note")
                    .font(.headline)
                Spacer()
                Text("\(grade?.score?.intValue ?? 0) / \(question.bareme?.intValue ?? 0)")
                    .font(.title3.bold())
                    .foregroundColor(palette.sectPrimary)
            }
            
            // Score slider
            VStack(alignment: .leading, spacing: 8) {
                HStack {
                    Text("0")
                    Slider(
                        value: Binding(
                            get: { grade?.score?.doubleValue ?? 0 },
                            set: { onScoreChange($0) }
                        ),
                        in: 0...(question.bareme?.doubleValue ?? 20)
                    )
                    Text("\(question.bareme?.intValue ?? 20)")
                }
                .tint(.sectPrimary)
                
                TextField("Commentaire (optionnel)", text: Binding(
                    get: { grade?.commentaire ?? "" },
                    set: { onCommentChange($0.isEmpty ? nil : $0) }
                ), axis: .vertical)
                    .textFieldStyle(.roundedBorder)
                    .lineLimit(3...4)
            }
            
            HStack {
                Button(action: {}) {
                    Label("Note IA", systemImage: "wand.and.stars")
                }
                .buttonStyle(.bordered)
                .tint(.sectPrimary)
                
                Spacer()
                
                Button(action: {}) {
                    Label("Enregistrer", systemImage: "checkmark")
                }
                .buttonStyle(.borderedProminent)
                .disabled(true) // TODO: enable when score set
            }
        }
        .padding(16)
        .background(Color.sectSurface)
        .clipShape(RoundedRectangle(cornerRadius: 16))
    }
}

struct QuestionThumbnails: View {
    let questions: [QuestionForGrading]
    let currentIndex: Int
    let graded: Set<String>
    let onTap: (Int) -> Unit
    let palette: Color
    
    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Questions")
                .font(.subheadline.bold())
            
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(questions.indices, id: \.self) { index in
                        let q = questions[index]
                        let isCurrent = index == currentIndex
                        let isGraded = graded.contains(q.id)
                        
                        Button(action: {}) {
                            Text("\(index + 1)")
                                .font(.caption.bold())
                                .frame(width: 36, height: 36)
                                .background(
                                    Circle()
                                        .fill(
                                            isCurrent ? Color.sectPrimary :
                                            isGraded ? Color.sectSuccess : Color.sectSurfaceVariant
                                        )
                                )
                                .foregroundColor(
                                    isCurrent ? .white :
                                    isGraded ? .white : .secondary
                                )
                        }
                        .buttonStyle(PlainButtonStyle())
                    }
                }
            }
            .padding(.horizontal, 16)
        }
    }
}

struct BottomActionsBar: View {
    let currentIndex: Int
    let total: Int
    let onPrevious: () -> Unit
    let onNext: () -> Unit
    let onFinalize: () -> Unit
    let onReturn: () -> Unit
    let isFinalizing: Bool
    let palette: Color
    
    var body: some View {
        HStack(spacing: 12) {
            Button(action: onPrevious) {
                Label("Précédent", systemImage: "chevron.left")
            }
            .buttonStyle(.bordered)
            .disabled(currentIndex == 0)
            
            Spacer()
            
            Button(action: onFinalize) {
                Label("Finaliser", systemImage: "checkmark.circle.fill")
            }
            .buttonStyle(.borderedProminent)
            .tint(.green)
            
            Button(action: onReturn) {
                Label("Retourner", systemImage: "arrow.uturn.left")
            }
            .buttonStyle(.borderedProminent)
            .tint(.orange)
            
            Button(action: {}) {
                Label("Suivant", systemImage: "chevron.right")
            }
            .buttonStyle(.bordered)
            .disabled(false) // TODO: check if last
        }
        .padding(16)
        .background(Color.sectSurface)
    }
}

struct ConfirmDialog: View {
    let title: String
    let message: String
    let confirmText: String
    let confirmColor: Color
    let onConfirm: () -> Unit
    let onCancel: () -> Unit
    
    var body: some View {
        ZStack {
            Color.black.opacity(0.3)
                .ignoresSafeArea()
                .onTapGesture { }
            
            VStack(spacing: 20) {
                Text(title)
                    .font(.title2.bold())
                Text(message)
                    .multilineTextAlignment(.center)
                    .foregroundColor(.secondary)
                
                HStack(spacing: 16) {
                    Button("Annuler") { }
                        .buttonStyle(.bordered)
                    
                    Button(action: {}) {
                        Text(confirmText)
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(confirmColor)
                }
            }
            .padding(24)
            .background(Color.sectSurface)
            .clipShape(RoundedRectangle(cornerRadius: 16))
            .padding(24)
        }
    }
}