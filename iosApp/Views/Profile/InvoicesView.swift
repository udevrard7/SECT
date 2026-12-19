//
//  InvoicesView.swift
//  SECT iOS
//

import SwiftUI
import shared

struct InvoicesView: View {
    @StateObject var viewModel: ProfileViewModelWrapper
    @Environment(\.dismiss) var dismiss
    @Environment(\.colorScheme) var colorScheme
    
    @State private var selectedStatus: InvoiceStatus? = nil
    @State private var searchText = ""
    
    var body: some View {
        let uiState = viewModel.uiState
        
        NavigationStack {
            if case .success(let state) = uiState {
                let invoices = state.invoices
                let filtered = invoices.filter { inv in
                    (selectedStatus == nil || inv.status == selectedStatus) &&
                    (searchText.isEmpty || inv.invoiceNumber.localizedCaseInsensitiveContains(searchText) || inv.id.localizedCaseInsensitiveContains(searchText))
                }
                
                NavigationStack {
                    List {
                        // Stats
                        Section {
                            let paid = invoices.filter { $0.status == .paid }.reduce(0) { $0 + $1.totalAmount.intValue }
                            let due = invoices.filter { $0.status == .unpaid }.reduce(0) { $0 + $1.totalAmount.intValue }
                            let pending = invoices.filter { $0.status == .issued }.reduce(0) { $0 + $1.totalAmount.intValue }
                            
                            HStack(spacing: 12) {
                                StatPill(value: "\(paid) XOF", label: "Payé", icon: "checkmark.circle.fill", color: .green)
                                StatPill(value: "\(due) XOF", label: "Dû", icon: "exclamationmark.triangle.fill", color: .orange)
                                StatPill(value: "\(pending) XOF", label: "En attente", icon: "clock.fill", color: .blue)
                            }
                            .listRowBackground(Color.clear)
                        }
                        
                        // Filters
                        Section {
                            TextField("Rechercher...", text: $searchText)
                                .textFieldStyle(.roundedBorder)
                            
                            Picker("Statut", selection: $selectedStatus) {
                                Text("Tous").tag(nil as InvoiceStatus?)
                                ForEach(InvoiceStatus.allCases, id: \.self) { status in
                                    Text(status.label).tag(status as InvoiceStatus?)
                                }
                            }
                            .pickerStyle(.menu)
                        }
                        
                        // List
                        Section {
                            if filtered.isEmpty {
                                ContentUnavailableView(
                                    searchText.isEmpty ? "Aucune facture" : "Aucun résultat",
                                    systemImage: searchText.isEmpty ? "doc.text.fill" : "magnifyingglass",
                                    description: Text(searchText.isEmpty ? "Aucune facture pour le moment" : "Essayez d'autres termes")
                                )
                                .listRowBackground(Color.clear)
                            } else {
                                ForEach(filtered) { invoice in
                                    InvoiceRow(invoice: invoice, onDownload: { viewModel.downloadInvoice(invoice.id) })
                                }
                            }
                        }
                    }
                    .listStyle(.insetGrouped)
                    .searchable(text: $searchText, prompt: "Rechercher facture...")
                    .refreshable { viewModel.loadAll() }
                    .navigationTitle("Factures")
                    .toolbar {
                        ToolbarItem(placement: .navigationBarTrailing) {
                            Menu {
                                Button("Exporter CSV") { /* Export */ }
                                Button("Actualiser") { viewModel.loadAll() }
                            } label: {
                                Image(systemName: "ellipsis.circle")
                            }
                        }
                    }
                }
            }
        }
    }
}

struct InvoiceRow: View {
    let invoice: Invoice
    let onDownload: () -> Void
    
    var body: some View {
        let statusColor = statusColor(for: invoice.status)
        
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 4) {
                HStack {
                    Text("Facture #\(invoice.invoiceNumber)")
                        .font(.subheadline.weight(.semibold))
                    StatusBadge(status: invoice.status)
                }
                Text("\(invoice.billingPeriodStart.formatted(.dateTime.day().month().year())) – \(invoice.billingPeriodEnd.formatted(.dateTime.day().month().year()))")
                    .font(.caption)
                    .foregroundColor(.secondary)
            }
            
            Spacer()
            
            VStack(alignment: .trailing, spacing: 4) {
                Text("\(invoice.totalAmount.intValue) \(invoice.currency)")
                    .font(.headline.bold())
                    .foregroundColor(statusColor)
                
                Button(action: onDownload) {
                    Label("Télécharger", systemImage: "arrow.down.circle.fill")
                }
                .buttonStyle(.bordered)
                .controlSize(.small)
            }
        }
        .padding(.vertical, 4)
    }
    
    private func statusColor(for status: InvoiceStatus) -> Color {
        switch status {
        case .paid: return .green
        case .unpaid: return .red
        case .issued: return .orange
        default: return .gray
        }
    }
}

struct StatusBadge: View {
    let status: InvoiceStatus
    
    var body: some View {
        Text(status.label)
            .font(.caption2.weight(.medium))
            .padding(.horizontal, 8)
            .padding(.vertical, 2)
            .background(statusColor.opacity(0.15))
            .foregroundColor(statusColor)
            .clipShape(Capsule())
    }
    
    private var statusColor: Color {
        switch status {
        case .paid: return .green
        case .unpaid: return .red
        case .issued: return .orange
        default: return .gray
        }
    }
}

private let InvoiceStatus_allCases: [InvoiceStatus] = [.paid, .unpaid, .issued, .cancelled, .draft, .refunded]

enum InvoiceStatus: String, CaseIterable {
    case paid = "PAYEE"
    case unpaid = "IMPAYEE"
    case issued = "EMISE"
    case cancelled = "ANNULEE"
    case draft = "BROUILLON"
    case refunded = "REMBOURSEE"
    
    var label: String {
        switch self {
        case .paid: return "Payée"
        case .unpaid: return "Impayée"
        case .issued: return "Émise"
        case .cancelled: return "Annulée"
        case .draft: return "Brouillon"
        case .refunded: return "Remboursée"
        }
    }
}

extension Invoice {
    var status: InvoiceStatus {
        InvoiceStatus(rawValue: status) ?? .issued
    }
}