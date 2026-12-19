//
//  EpreuveFormView.swift
//  SECT iOS
//

import SwiftUI
import shared

struct EpreuveFormView: View {
    @EnvironmentObject var router: AppRouter
    @StateObject var viewModel: TravailViewModelWrapper
    let epreuveToEdit: Epreuve?
    let onSuccess: () -> Void
    let onBack: () -> Unit
    
    @State private var titre = ""
    @State private var description = ""
    @State private var duree = 60
    @State private var dateDebut = Date().addingTimeInterval(86400) // Tomorrow 9 AM
    @State private var dateFin = Date().addingTimeInterval(86400 + 7200) // Tomorrow 11 AM
    @State private var sessionExamen = "NORMALE"
    @State private var melangeQuestions = false
    @State private var melangePropositions = false
    @State private var blocageRetour = false
    @State private var noteTotal = 20.0
    @State private var delaiGrace = 0
    
    @Environment(\.dismiss) var dismiss
    @Environment(\.colorScheme) var colorScheme
    
    private var isEditing: Bool { epreuveToEdit != nil }
    private var isFormValid: Bool { !titre.isEmpty && duree > 0 && dateDebut < dateFin }
    
    var body: some View {
        NavigationStack {
            Form {
                Section(header: Text("Informations principales").font(.headline.bold())) {
                    SectTextField(
                        title: "Titre *",
                        text: $titre,
                        placeholder: "Ex: Contrôle continu Algèbre L1"
                    )
                    
                    SectTextField(
                        title: "Description",
                        text: $description,
                        placeholder: "Description de l'épreuve (optionnel)",
                        maxLines: 3
                    )
                }
                
                Section(header: Text("Planification").font(.headline.bold())) {
                    DatePicker("Date début *", selection: $dateDebut, displayedComponents: [.date, .hourAndMinute])
                    DatePicker("Date fin *", selection: $dateFin, displayedComponents: [.date, .hourAndMinute])
                    
                    Stepper("Durée (min): \(duree)", value: $duree, in: 1...480, step: 5)
                    
                    Picker("Session", selection: $sessionExamen) {
                        ForEach(SessionExamen.allCases, id: \.self) { session in
                            Text(session.label).tag(session.rawValue)
                        }
                    }
                }
                
                Section(header: Text("Options").font(.headline.bold())) {
                    Toggle("Mélanger questions", isOn: $melangeQuestions)
                    ToggleRow(label: "Mélanger propositions (QCM/QCU)", isOn: $melangePropositions)
                    ToggleRow(label: "Bloquer retour arrière", isOn: $blocageRetour)
                }
                
                Section(header: Text("Notation").font(.headline.bold())) {
                    Stepper("Note totale: \(Int(noteTotal))", value: $noteTotal, in: 1...100, step: 0.5)
                    Stepper("Délai de grâce: \(delaiGrace) min", value: $delaiGrace, in: 0...60)
                }
                
                Section {
                    Button(action: submitForm) {
                        HStack {
                            Spacer()
                            if isEditing {
                                Text("Enregistrer")
                            } else {
                                Text("Créer")
                            }
                            Spacer()
                        }
                        .disabled(!isFormValid)
                    }
                    .buttonStyle(.borderedProminent)
                    .listRowBackground(Color.clear)
                }
            }
            .navigationTitle(isEditing ? "Modifier l'épreuve" : "Nouvelle épreuve")
            .toolbar {
                ToolbarItem(placement: .navigationBarLeading) {
                    Button("Annuler") { onBack() }
                }
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button(isEditing ? "Enregistrer" : "Créer") { submitForm() }
                        .disabled(!isFormValid)
                }
            }
            .onAppear {
                if let epreuve = epreuveToEdit {
                    // Load existing data
                    titre = epreuve.titre
                    description = epreuve.description ?? ""
                    duree = epreuve.duree
                    dateDebut = ISO8601DateFormatter().date(from: epreuve.dateDebut) ?? Date()
                    dateFin = ISO8601DateFormatter().date(from: epreuve.dateFin) ?? Date()
                    sessionExamen = epreuve.sessionExamen
                    melangeQuestions = epreuve.melangeQuestions
                    melangePropositions = epreuve.melangePropositions
                    blocageRetour = epreuve.blocageRetour
                    noteTotal = epreuve.noteTotal ?? 20.0
                    delaiGrace = epreuve.delaiGrace
                } else {
                    // Default to tomorrow 9 AM
                    dateDebut = Calendar.current.date(byAdding: .day, value: 1, to: Date())?
                        .settingTime(hour: 9, minute: 0) ?? Date()
                    dateFin = Calendar.current.date(byAdding: .day, value: 1, to: Date())?
                        .settingTime(hour: 11, minute: 0) ?? Date()
                }
            }
        }
    }
    
    private func submitForm() {
        let params = CreateEpreuveParams(
            titre: titre,
            description: description.isEmpty ? nil : description,
            duree: duree,
            dateDebut: ISO8601DateFormatter().string(from: dateDebut),
            dateFin: ISO8601DateFormatter().string(from: dateFin),
            uniteEnseignementId: "", // TODO: from context
            sessionExamen: sessionExamen,
            melangeQuestions: melangeQuestions,
            melangePropositions: melangePropositions,
            blocageRetour: blocageRetour,
            noteTotal: noteTotal,
            delaiGrace: delaiGrace
        )
        
        if isEditing {
            // Update
        } else {
            viewModel.createEpreuve(params)
        }
    }
}

struct ToggleRow: View {
    let label: String
    @Binding var isOn: Bool
    
    var body: some View {
        Toggle(label, isOn: $label)
            .tint(.sectPrimary)
    }
}