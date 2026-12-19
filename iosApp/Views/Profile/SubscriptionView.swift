//
//  SubscriptionView.swift
//  SECT iOS
//

import SwiftUI
import shared

struct SubscriptionView: View {
    @StateObject var viewModel: ProfileViewModelWrapper
    @Environment(\.dismiss) var dismiss
    @Environment(\.colorScheme) var colorScheme
    
    @State private var showCancelConfirm = false
    @State private var showDowngradeConfirm = false
    
    var body: some View {
        let uiState = viewModel.uiState
        
        NavigationStack {
            if case .success(let state) = uiState {
                let subscription = state.subscription
                let status = state.subscriptionStatus
                let plans = state.plans
                
                ScrollView {
                    LazyVStack(spacing: 20) {
                        // Current Plan
                        CurrentPlanCard(
                            subscription: subscription,
                            status: status,
                            onManagePayment: { viewModel.initiatePayment(subscription?.id ?? "") },
                            onCancel: { showCancelConfirm = true },
                            onDowngrade: { showDowngradeConfirm = true },
                            onRenew: { viewModel.renewSubscription(subscription?.id ?? "", nil) }
                        )
                        
                        // Invoices
                        SectionHeader(title: "Factures récentes", action: "Voir tout") {
                            viewModel.navigateToInvoices()
                        }
                        .padding(.horizontal, 16)
                        
                        if state.invoices.isEmpty {
                            EmptyStateView.noData(
                                icon: "doc.text.fill",
                                title: "Aucune facture",
                                subtitle: "Vos factures apparaîtront ici après paiement"
                            )
                        } else {
                            LazyVStack(spacing: 12) {
                                ForEach(state.invoices.prefix(5)) { invoice in
                                    InvoiceCard(
                                        invoice: invoice,
                                        onDownload: { viewModel.downloadInvoice(invoice.id) }
                                    )
                                }
                            }
                        }
                        
                        // Available Plans
                        SectionHeader(title: "Plans disponibles")
                            .padding(.horizontal, 16)
                        
                        LazyVStack(spacing: 16) {
                            ForEach(plans) { plan in
                                PlanCard(
                                    plan: plan,
                                    isCurrent: subscription?.planId == plan.id,
                                    onSelect: {
                                        if subscription?.planId != plan.id {
                                            viewModel.createSubscription(plan.id, nil, nil)
                                        }
                                    }
                                )
                            }
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.bottom, 32)
                }
            }
            .navigationTitle("Abonnement")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .navigationBarLeading) {
                    Button("Fermer") { dismiss() }
                }
            }
            
            // Modals
            .alert("Annuler l'abonnement", isPresented: $showCancelConfirm) {
                Button("Annuler", role: .cancel) { }
                Button("Confirmer l'annulation", role: .destructive) {
                    viewModel.cancelSubscription(state.subscription?.id ?? "", "Utilisateur")
                }
            } message: {
                Text("Votre abonnement restera actif jusqu'à la fin de la période payée. Êtes-vous sûr ?")
            }
            .alert("Passer au plan Gratuit", isPresented: $showDowngradeConfirm) {
                Button("Annuler", role: .cancel) { }
                Button("Confirmer le downgrade") {
                    viewModel.downgradeSubscription(state.subscription?.id ?? "")
                }
            } message: {
                Text("Vous perdrez les fonctionnalités Premium. Le changement prendra effet au prochain cycle.")
            }
        } else {
            ProgressView()
                .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
    }
}

// MARK: - Subviews

struct CurrentPlanCard: View {
    let subscription: Subscription?
    let status: SubscriptionStatusDetail?
    let onManagePayment: () -> Unit
    let onCancel: () -> Unit
    let onDowngrade: () -> Unit
    let onRenew: () -> Unit
    
    var body: some View {
        let sub = subscription
        let plan = sub?.plan
        let statusValue = subscription?.status ?? .expired
        
        VStack(alignment: .leading, spacing: 16) {
            // Header
            HStack(alignment: .top, spacing: 12) {
                ZStack {
                    Circle()
                        .fill(Color.blue.opacity(0.15))
                        .frame(width: 56, height: 56)
                    Image(systemName: "creditcard.fill")
                        .font(.title2)
                        .foregroundColor(.blue)
                }
                
                VStack(alignment: .leading, spacing: 4) {
                    Text(plan?.name ?? "Aucun plan")
                        .font(.title3.bold())
                    Text(plan?.type?.label ?? "Inconnu")
                        .font(.subheadline)
                        .foregroundColor(.secondary)
                }
                
                Spacer()
                
                SubscriptionStatusBadge(
                    status: sub?.status ?? .expired,
                    daysRemaining: status?.daysRemaining
                )
            }
            
            Divider()
            
            // Stats
            HStack(spacing: 16) {
                StatPill(value: "\(status?.daysRemaining ?? 0)", label: "Jours restants", icon: "calendar", color: .blue)
                StatPill(value: sub?.billingCycle?.label ?? "—", label: "Cycle", icon: "arrow.clockwise", color: .green)
                StatPill(value: "\(sub?.amount?.intValue ?? 0) \(sub?.currency ?? "XOF")", label: "Montant", icon: "eurosign.circle.fill", color: .orange)
            }
            
            Divider()
            
            // Actions
            HStack(spacing: 12) {
                Button(action: onManagePayment) {
                    Label("Paiement", systemImage: "creditcard.fill")
                        .frame(maxWidth: .infinity)
                }
                .buttonStyle(.borderedProminent)
                .tint(.blue)
                
                Button(action: onRenew) {
                    Label("Renouveler", systemImage: "arrow.clockwise")
                }
                .buttonStyle(.bordered)
                .tint(.green)
                
                Button(action: onDowngrade) {
                    Label("Downgrade", systemImage: "arrow.down.circle")
                }
                .buttonStyle(.bordered)
                .tint(.orange)
            }
        }
        .padding(16)
        .background(Color.sectSurface)
        .clipShape(RoundedRectangle(cornerRadius: 16))
        .shadow(color: .black.opacity(0.05), radius: 8, x: 0, y: 4)
    }
}

struct StatPill: View {
    let value: String
    let label: String
    let icon: String
    let color: Color
    
    var body: some View {
        VStack(spacing: 4) {
            Image(systemName: icon)
                .font(.title3)
                .foregroundColor(color)
            Text(value)
                .font(.headline.bold())
            Text(label)
                .font(.caption)
                .foregroundColor(.secondary)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 12)
        .background(Color.sectSurfaceVariant)
        .clipShape(RoundedRectangle(cornerRadius: 12))
    }
}

struct PlanCard: View {
    let plan: SubscriptionPlan
    let isCurrent: Bool
    let onSelect: () -> Unit
    
    var body: some View {
        let isPopular = plan.isPopular
        
        Button(action: onSelect) {
            VStack(alignment: .leading, spacing: 16) {
                // Header
                HStack(alignment: .top, spacing: 12) {
                    ZStack {
                        Circle()
                            .fill(isCurrent ? Color.blue : Color.blue.opacity(0.15))
                            .frame(width: 48, height: 48)
                        Image(systemName: plan.type.icon)
                            .font(.title3)
                            .foregroundColor(isCurrent ? .white : .blue)
                    }
                    
                    VStack(alignment: .leading, spacing: 4) {
                        HStack {
                            Text(plan.name)
                                .font(.headline.bold())
                            if isPopular {
                                Text("POPULAIRE")
                                    .font(.caption2.bold())
                                    .padding(.horizontal, 6)
                                    .padding(.vertical, 1)
                                    .background(Color.orange)
                                    .foregroundColor(.white)
                                    .clipShape(Capsule())
                            }
                        }
                        Text(plan.type.label)
                            .font(.caption)
                            .foregroundColor(.secondary)
                    }
                    
                    Spacer()
                    
                    if isCurrent {
                        Text("Actuel")
                            .font(.caption.bold())
                            .padding(.horizontal, 8)
                            .padding(.vertical, 4)
                            .background(Color.blue.opacity(0.15))
                            .foregroundColor(.blue)
                            .clipShape(Capsule())
                    }
                }
                
                Text(plan.description)
                    .font(.subheadline)
                    .foregroundColor(.secondary)
                    .lineLimit(3)
                
                // Features
                VStack(alignment: .leading, spacing: 6) {
                    ForEach(plan.features, id: \.self) { feature in
                        HStack(spacing: 8) {
                            Image(systemName: "checkmark.circle.fill")
                                .foregroundColor(.green)
                                .font(.caption)
                            Text(feature)
                                .font(.subheadline)
                        }
                    }
                    
                    // Price & Action
                    HStack(alignment: .bottom) {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("\(plan.amount.intValue) \(plan.currency)")
                                .font(.title2.bold())
                                .foregroundColor(.blue)
                            Text("/ \(plan.billingCycle.label)")
                                .font(.caption)
                                .foregroundColor(.secondary)
                        }
                        
                        Spacer()
                        
                        Button(isCurrent ? "Plan actuel" : "Choisir") {
                        }
                        .buttonStyle(.borderedProminent)
                        .tint(isCurrent ? .gray : .blue)
                        .disabled(isCurrent)
                    }
                }
                .padding(16)
                .background(Color.sectSurface)
                .clipShape(RoundedRectangle(cornerRadius: 16))
                .overlay(
                    RoundedRectangle(cornerRadius: 16)
                        .stroke(isCurrent ? Color.blue : Color.clear, lineWidth: 2)
                )
                .shadow(color: .black.opacity(0.05), radius: 8, x: 0, y: 4)
            }
        }
    }
}

struct InvoiceCard: View {
    let invoice: Invoice
    let onDownload: () -> Unit
    
    var body: some View {
        let statusColor = statusColor(for: invoice.status)
        
        HStack(spacing: 16) {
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
            
            VStack(alignment: .trailing, spacing: 8) {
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
        .padding(16)
        .background(Color.sectSurface)
        .clipShape(RoundedRectangle(cornerRadius: 12))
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

struct SectionHeader: View {
    let title: String
    var action: String? = nil
    var actionHandler: (() -> Void)? = nil
    
    var body: some View {
        HStack {
            Text(title)
                .font(.headline.bold())
            Spacer()
            if let action = action, let handler = actionHandler {
                Button(action, action: handler)
                    .font(.subheadline)
                    .foregroundColor(.blue)
            }
        }
    }
}

struct EmptyStateView: View {
    let icon: String
    let title: String
    let subtitle: String
    var actionText: String? = nil
    var action: (() -> Void)? = nil
    
    var body: some View {
        VStack(spacing: 16) {
            Image(systemName: icon)
                .font(.system(size: 48))
                .foregroundColor(.secondary.opacity(0.5))
            Text(title)
                .font(.headline)
            Text(subtitle)
                .font(.subheadline)
                .foregroundColor(.secondary)
                .multilineTextAlignment(.center)
            if let actionText = actionText, let action = action {
                Button(actionText, action: action)
                    .buttonStyle(.bordered)
            }
        }
        .frame(maxWidth: .infinity)
        .padding(32)
    }
}

struct EmptyStateView {
    static func noData(
        icon: String = "tray",
        title: String,
        subtitle: String,
        actionText: String? = nil,
        action: (() -> Void)? = nil
    ) -> EmptyStateView {
        EmptyStateView(
            icon: icon,
            title: title,
            subtitle: subtitle,
            actionText: actionText,
            action: action
        )
    }
}