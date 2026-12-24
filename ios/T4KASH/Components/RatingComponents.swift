import SwiftUI

/// Estrellas de solo lectura.
struct RatingStars: View {
    let puntuacion: Int
    var font: Font = .footnote

    var body: some View {
        HStack(spacing: 2) {
            ForEach(1...5, id: \.self) { star in
                Image(systemName: star <= puntuacion ? "star.fill" : "star")
                    .font(font)
                    .foregroundStyle(Theme.Color.warning)
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(puntuacion) de 5 estrellas")
    }
}

/// Una calificación con su título, como se ve en el detalle del trabajo.
struct RatingSummary: View {
    let title: String
    let rating: JobRating

    var body: some View {
        VStack(alignment: .leading, spacing: Theme.Spacing.xxs) {
            Text(title)
                .font(Theme.Font.captionEmphasis)
                .foregroundStyle(Theme.Color.textMuted)
            RatingStars(puntuacion: rating.puntuacion)
            if let comentario = rating.comentario, !comentario.isEmpty {
                Text(comentario)
                    .font(Theme.Font.subheadline)
                    .foregroundStyle(Theme.Color.text)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

/// Formulario para calificar a la otra parte. `onSubmit` devuelve el error, o
/// `nil` si se envió.
struct RatingSheet: View {
    let onSubmit: (Int, String) async -> String?

    @Environment(\.dismiss) private var dismiss
    @State private var puntuacion = 0
    @State private var comentario = ""
    @State private var errorMessage: String?

    private var isValid: Bool {
        Validation.isValidRating(puntuacion: puntuacion, comentario: comentario)
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: Theme.Spacing.md) {
                    if let errorMessage {
                        InlineErrorBanner(message: errorMessage)
                    }

                    Text("¿Cómo fue tu experiencia? Tu calificación se ve en el perfil público.")
                        .font(Theme.Font.subheadline)
                        .foregroundStyle(Theme.Color.textMuted)

                    starPicker

                    LabeledField(label: "Comentario (opcional)", hint: commentHint) {
                        TextField("Contá qué salió bien o qué mejorar", text: $comentario, axis: .vertical)
                            .lineLimit(3...6)
                    }

                    AsyncButton {
                        errorMessage = await onSubmit(puntuacion, comentario)
                        if errorMessage == nil { dismiss() }
                    } label: {
                        Text("Enviar calificación")
                    }
                    .buttonStyle(PrimaryButtonStyle())
                    .disabled(!isValid)
                }
                .padding(Theme.Spacing.md)
            }
            .screenBackground()
            .navigationTitle("Calificar")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancelar") { dismiss() }
                }
            }
        }
    }

    private var commentHint: String {
        "\(comentario.utf16.count)/\(Validation.maximumRatingComment)"
    }

    private var starPicker: some View {
        VStack(spacing: Theme.Spacing.xs) {
            HStack(spacing: Theme.Spacing.xs) {
                ForEach(1...5, id: \.self) { star in
                    Button {
                        puntuacion = star
                    } label: {
                        Image(systemName: star <= puntuacion ? "star.fill" : "star")
                            .font(.title)
                            .foregroundStyle(Theme.Color.warning)
                            .frame(minWidth: 44, minHeight: 44)
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(star == 1 ? "1 estrella" : "\(star) estrellas")
                    .accessibilityAddTraits(star == puntuacion ? .isSelected : [])
                }
            }

            if puntuacion == 0 {
                Text("Elegí de 1 a 5 estrellas.")
                    .font(Theme.Font.caption)
                    .foregroundStyle(Theme.Color.textMuted)
            }
        }
        .frame(maxWidth: .infinity)
    }
}

/// Promedio, total e insignia de un perfil. Todo lo calcula el backend.
struct ReputationCard: View {
    let profile: PublicProfile
    let emptyMessage: String

    var body: some View {
        VStack(alignment: .leading, spacing: Theme.Spacing.sm) {
            HStack {
                SectionHeader("Reputación")
                if let insignia = profile.insignia {
                    StatusPill(text: insignia, tint: Theme.Color.success, icon: "rosette")
                }
            }

            if let promedio = profile.promedioCalificacion, profile.totalCalificaciones > 0 {
                HStack(spacing: Theme.Spacing.xs) {
                    RatingStars(puntuacion: Int(promedio.rounded()))
                        .accessibilityHidden(true)
                    Text(String(format: "%.1f", promedio))
                        .font(Theme.Font.headline.monospacedDigit())
                        .foregroundStyle(Theme.Color.text)
                    Text("(\(profile.totalCalificacionesLegible))")
                        .font(Theme.Font.caption)
                        .foregroundStyle(Theme.Color.textMuted)
                }
                .accessibilityElement(children: .combine)
            } else {
                Text(emptyMessage)
                    .font(Theme.Font.subheadline)
                    .foregroundStyle(Theme.Color.textMuted)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .cardSurface()
    }
}

/// Últimas reseñas recibidas, tal como las ordena el backend.
struct RecentReviewsCard: View {
    let reviews: [JobRating]

    var body: some View {
        VStack(alignment: .leading, spacing: Theme.Spacing.sm) {
            SectionHeader("Últimas reseñas")

            ForEach(reviews) { review in
                VStack(alignment: .leading, spacing: Theme.Spacing.xxs) {
                    HStack {
                        Text(authorName(of: review))
                            .font(Theme.Font.footnote.weight(.semibold))
                            .foregroundStyle(Theme.Color.text)
                        Spacer(minLength: Theme.Spacing.xs)
                        RatingStars(puntuacion: review.puntuacion, font: .caption)
                    }
                    if let comentario = review.comentario, !comentario.isEmpty {
                        Text(comentario)
                            .font(Theme.Font.subheadline)
                            .foregroundStyle(Theme.Color.text)
                    }
                    Text(DisplayFormatter.relative(review.fechaCalificacion))
                        .font(Theme.Font.caption)
                        .foregroundStyle(Theme.Color.textMuted)
                }
                .frame(maxWidth: .infinity, alignment: .leading)

                if review.id != reviews.last?.id {
                    Divider().overlay(Theme.Color.border)
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .cardSurface()
    }

    private func authorName(of review: JobRating) -> String {
        guard let arroba = review.calificador?.arroba, !arroba.isEmpty else {
            return "Usuario T4KASH"
        }
        return arroba
    }
}
