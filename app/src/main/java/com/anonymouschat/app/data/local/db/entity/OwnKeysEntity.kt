package com.anonymouschat.app.data.local.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Claves de larga duración X3DH pertenecientes a este dispositivo.
 *
 * Existe EXACTAMENTE UNA fila en esta tabla por cada identidad activa en el dispositivo
 * (el [accountId] coincide con la cuenta activa). Si el dispositivo maneja múltiples
 * cuentas, cada cuenta tiene su propia fila aislada aquí.
 *
 * All keys stored as raw bytes, base64-encoded as text.
 */
@Entity(tableName = "own_keys")
data class OwnKeysEntity(

    /**
     * ID único de la cuenta local a la que pertenecen estas claves criptográficas.
     * Funciona como Clave Primaria (PrimaryKey) para aislar datos si hay múltiples cuentas en el mismo teléfono.
     */
    @PrimaryKey
    val accountId: String,

    /**
     * Clave Privada de Identidad (Identity Key - IK_priv).
     * Es tu "documento de identidad" criptográfico definitivo. Se genera una sola vez al registrarte
     * y NUNCA sale de tu teléfono. Sirve para firmar tu Signed Prekey y para el intercambio X3DH.
     */
    val identityKeyPrivate: String,

    /**
     * Clave Pública de Identidad (Identity Key - IK_pub).
     * La versión pública de tu identidad. Se sube al servidor para que otros usuarios
     * puedan verificar de manera unívoca que están iniciando un chat contigo.
     */
    val identityKeyPublic: String,

    /**
     * Clave Privada Previa Firmada (Signed Prekey - SPK_priv).
     * Clave de duración media que vive en tu dispositivo. Se usa en la matemática de X3DH
     * para establecer la primera llamada o mensaje de un chat aunque estés desconectado.
     */
    val signedPrekeyPrivate: String,

    /**
     * Clave Pública Previa Firmada (Signed Prekey - SPK_pub).
     * La versión pública de la Signed Prekey. Se sube al servidor para que otros usuarios
     * la descarguen al momento de escribirte por primera vez.
     */
    val signedPrekeyPublic: String,

    /**
     * Firma Digital de la Signed Prekey (Sig(IK_priv, SPK_pub)).
     * Es la prueba matemática creada con tu [identityKeyPrivate] que demuestra que la [signedPrekeyPublic]
     * te pertenece a ti y no a un atacante (MITM) que intente suplantarte en el servidor.
     */
    val signedPrekeySignature: String,

    /**
     * Marca de tiempo (timestamp en ms) de cuándo se generaron o rotaron estas claves por última vez.
     * Es vital para la higiene criptográfica: la Signed Prekey debe rotarse periódicamente (ej. cada 1 a 4 semanas).
     */
    val createdAt: Long
)