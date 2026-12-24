import Foundation

/// Estado de carga de una pantalla.
///
/// Obliga a que cada vista contemple carga, vacío, error y contenido, en vez de
/// mostrar una lista en blanco cuando algo falla.
enum LoadState<Value: Equatable>: Equatable {
    case idle
    case loading
    case loaded(Value)
    case failed(String)

    var value: Value? {
        if case let .loaded(value) = self { return value }
        return nil
    }

    var isLoading: Bool {
        if case .loading = self { return true }
        return false
    }

    var errorMessage: String? {
        if case let .failed(message) = self { return message }
        return nil
    }

    /// Registra una carga fallida. Si ya había contenido lo conserva y devuelve
    /// el mensaje, para mostrarlo aparte; si no, el estado pasa a error.
    mutating func fail(with error: Error) -> String? {
        let message = ErrorPresenter.message(for: error)
        guard value != nil else {
            self = .failed(message)
            return nil
        }
        // Salir de la pantalla cancela la carga: no hay nada que avisar.
        if let apiError = error as? APIError, apiError == APIError.cancelled { return nil }
        return message
    }
}

extension LoadState where Value: Collection {
    /// `true` cuando la carga terminó bien pero no hay nada que mostrar.
    var isEmpty: Bool {
        if case let .loaded(value) = self { return value.isEmpty }
        return false
    }
}

/// Traduce cualquier error a un mensaje presentable.
enum ErrorPresenter {
    static func message(for error: Error) -> String {
        if let apiError = error as? APIError {
            return apiError.errorDescription ?? "Ocurrió un error inesperado."
        }
        if let localized = error as? LocalizedError, let description = localized.errorDescription {
            return description
        }
        return error.localizedDescription
    }
}
