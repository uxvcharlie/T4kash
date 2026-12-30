import Foundation

// Retiros del saldo a una cuenta bancaria.

/// `finance/dto/PayoutAccountResponse`. El backend nunca devuelve el número completo.
struct PayoutAccount: Codable, Equatable {
    let banco: String
    let nombreBanco: String?
    let tipoCuenta: String
    let titular: String
    let ultimosCuatro: String?
    let fechaActualizacion: Date?

    var resumen: String { WithdrawalText.account(banco: nombreBanco, ultimosCuatro: ultimosCuatro) }
}

/// `finance/dto/WithdrawalResponse`
struct Withdrawal: Codable, Identifiable, Equatable {
    let idRetiro: Int
    let monto: Decimal
    let moneda: String
    let estado: String
    /// El saldo de Sandbox es de prueba: no llega dinero real al banco.
    let esPrueba: Bool
    let nombreBanco: String?
    let ultimosCuatro: String?
    let referencia: String?
    let motivoRechazo: String?
    let fechaSolicitud: Date?
    let fechaActualizacion: Date?
    let fechaPago: Date?

    var id: Int { idRetiro }
    var estadoLegible: String { Domain.EstadoRetiro.label(estado) }
    var cuenta: String { WithdrawalText.account(banco: nombreBanco, ultimosCuatro: ultimosCuatro) }

    /// El backend admite un solo retiro abierto por persona.
    var abierto: Bool {
        estado == Domain.EstadoRetiro.pendiente || estado == Domain.EstadoRetiro.enProceso
    }

    /// Solo antes de que alguien empiece la transferencia.
    var puedeCancelarse: Bool { estado == Domain.EstadoRetiro.pendiente }

    /// Qué pasó con el dinero.
    var explicacion: String? {
        switch estado {
        case Domain.EstadoRetiro.pendiente:
            "Ese dinero está apartado de tu saldo. Todavía nadie empezó la transferencia, "
                + "así que lo podés cancelar."
        case Domain.EstadoRetiro.enProceso:
            esPrueba
                ? "Administración lo está atendiendo. Es de prueba: no llega dinero real. "
                    + "Ya no se puede cancelar."
                : "Administración está haciendo la transferencia a tu banco. Ya no se puede cancelar."
        case Domain.EstadoRetiro.pagado:
            esPrueba
                ? "Era un retiro de prueba: no llegó dinero real a tu banco."
                : "Te transferimos el dinero a tu cuenta."
        case Domain.EstadoRetiro.cancelado:
            "Lo cancelaste. El dinero volvió a tu saldo."
        case Domain.EstadoRetiro.rechazado:
            "No se hizo la transferencia. El dinero volvió a tu saldo."
        default:
            nil
        }
    }
}

enum WithdrawalText {
    /// "BAC, terminada en 1234", con lo que haya mandado el servidor.
    static func account(banco: String?, ultimosCuatro: String?) -> String {
        var parts: [String] = []
        if let banco, !banco.isEmpty { parts.append(banco) }
        if let ultimosCuatro, !ultimosCuatro.isEmpty { parts.append("terminada en \(ultimosCuatro)") }
        return parts.isEmpty ? "Cuenta sin datos" : parts.joined(separator: ", ")
    }
}

/// Reglas del monto, iguales a las de `WithdrawalService` en el backend.
enum WithdrawalAmount {
    /// Un monto con dos decimales como máximo. `1,500` no se acepta: podría ser 1.5 o 1500.
    static func parse(_ text: String) -> Decimal? {
        let clean = text.filter { !$0.isWhitespace }
        guard clean.wholeMatch(of: #/[0-9]{1,10}([.,][0-9]{1,2})?/#) != nil else { return nil }
        return Validation.decimal(from: clean)
    }

    /// El mensaje para el campo, o `nil` si se puede pedir ese monto.
    static func error(for text: String, disponible: Decimal, minimo: Decimal) -> String? {
        if text.allSatisfy(\.isWhitespace) { return "Escribí cuánto querés retirar." }
        guard let monto = parse(text) else {
            return "No entendemos ese monto. Probá con 500 o 500.50."
        }
        if monto <= 0 { return "Tiene que ser mayor que cero." }
        if monto > disponible {
            return "Es más de lo que tenés disponible: \(DisplayFormatter.money(disponible))."
        }
        if monto < disponible, disponible <= minimo {
            return "Tu saldo no pasa del mínimo: solo lo podés retirar completo."
        }
        if monto < disponible, monto < minimo {
            return "El mínimo es \(DisplayFormatter.money(minimo)), salvo que retirés todo tu saldo."
        }
        return nil
    }
}

/// Qué puede hacer la persona ahora con su saldo.
enum WithdrawalStep: Equatable {
    /// El servidor es anterior a los retiros.
    case unavailable
    case loading
    case loadFailed(String)
    /// Una solicitud salió y no se sabe si llegó: primero hay que consultar.
    case uncertain
    case open(Withdrawal)
    case noBalance
    case verifyIdentity
    case addAccount
    /// Con `soloCompleto` el saldo no pasa del mínimo y solo se puede retirar entero.
    case ready(soloCompleto: Bool)
}

/// Formulario de la cuenta para recibir retiros.
struct PayoutAccountForm {
    enum Field: Hashable { case banco, tipo, titular, numero, numeroRepetido, password }

    var banco: Domain.Banco?
    var tipo: Domain.TipoCuenta?
    var titular = ""
    var numero = ""
    var numeroRepetido = ""
    var password = ""

    static let maximoTitular = 120
    private static let digitosValidos = 6...20

    /// El mensaje de cada campo que impide guardar. Vacío si está listo.
    var errores: [Field: String] {
        var errores: [Field: String] = [:]
        if banco == nil { errores[.banco] = "Elegí tu banco." }
        if tipo == nil { errores[.tipo] = "Elegí el tipo de cuenta." }

        let nombre = titular.trimmingCharacters(in: .whitespacesAndNewlines)
        if nombre.count < 3 {
            errores[.titular] = "Escribí el nombre como aparece en el banco."
        } else if nombre.count > Self.maximoTitular {
            errores[.titular] = "El nombre no puede superar los \(Self.maximoTitular) caracteres."
        }

        let digitos = Self.digitos(numero)
        if numero.allSatisfy(\.isWhitespace) {
            errores[.numero] = "Escribí el número de tu cuenta."
        } else if let digitos, !Self.digitosValidos.contains(digitos.count) {
            errores[.numero] = "Tiene que tener entre \(Self.digitosValidos.lowerBound) y "
                + "\(Self.digitosValidos.upperBound) dígitos. Escribiste \(digitos.count)."
        } else if digitos == nil {
            errores[.numero] = "Usá solo números. También valen los espacios y los guiones."
        }

        if numeroRepetido.allSatisfy(\.isWhitespace) {
            errores[.numeroRepetido] = "Escribí el número otra vez."
        } else if Self.digitos(numeroRepetido) != digitos {
            errores[.numeroRepetido] = "Los dos números no coinciden."
        }

        if password.isEmpty { errores[.password] = "Escribí tu contraseña." }
        return errores
    }

    /// El pedido para el servidor, o `nil` si todavía hay errores.
    var request: SavePayoutAccountRequest? {
        guard errores.isEmpty, let banco, let tipo, let digitos = Self.digitos(numero) else {
            return nil
        }
        return SavePayoutAccountRequest(
            banco: banco.rawValue,
            tipoCuenta: tipo.rawValue,
            titular: titular.trimmingCharacters(in: .whitespacesAndNewlines),
            numeroCuenta: digitos,
            password: password
        )
    }

    /// Solo los dígitos, o `nil` si hay algo más que espacios y guiones.
    static func digitos(_ text: String) -> String? {
        let clean = text.filter { !$0.isWhitespace && $0 != "-" }
        return clean.allSatisfy { $0.isASCII && $0.isNumber } ? clean : nil
    }
}

// MARK: - Peticiones

struct SavePayoutAccountRequest: Encodable, Equatable, CustomStringConvertible {
    let banco: String
    let tipoCuenta: String
    let titular: String
    let numeroCuenta: String
    let password: String

    /// Sin esto, un registro cualquiera mostraría la cuenta y la contraseña.
    var description: String { "SavePayoutAccountRequest(banco: \(banco))" }
}

struct CreateWithdrawalRequest: Encodable {
    let monto: Decimal
}
