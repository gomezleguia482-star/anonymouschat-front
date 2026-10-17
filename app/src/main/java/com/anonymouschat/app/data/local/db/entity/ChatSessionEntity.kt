package com.anonymouschat.app.data.local.db.entity

import androidx.room.Entity
import androidx.room.Index

@Entity(
    tableName = "chat_sessions",
    primaryKeys = ["accountId", "peerSessionId"],
    indices = [
        Index(value = ["accountId", "mySessionId"], unique = true)
    ]
)
data class ChatSessionEntity(
    val accountId: String,
    val peerSessionId: String,
    val mySessionId: String,
    val alias: String,
    val isBlocked: Boolean,
    val isFavorite: Boolean,

    /**
     * [rootKey] La clave maestra del estado actual de la conversación.
     * Cada vez que hay un intercambio de claves Diffie-Hellman (DH),
     * esta rootKey evoluciona usando una KDF (Función de Derivación de Claves).
     * De esta rootKey se derivan las Chain Keys de envío y recepción.
     */
    val rootKey: String,

    /**
     * [chainKeySend] Cadena de Envío actual.
     * Cada vez que redactas un mensaje, esta clave "gira" (se le aplica HMAC-SHA256):
     * genera una MessageKey para cifrar este mensaje específico y
     * se destruye a sí misma para crear la siguiente chainKeySend.
     */
    val chainKeySend: String,

    /**
     * Cadena de Recepción actual.
     * Hace lo mismo pero al recibir. Cada vez que llega un mensaje,
     * esta clave avanza un paso para derivar la clave que descifrará dicho mensaje.
     */
    val chainKeyReceive: String,

    /**
     * Tu clave privada DH efímera actual. Solo vive en tu dispositivo.
     */
    val ratchetPrivateKey: String,

    /**
     * Tu clave pública DH efímera actual.
     * Se la envías al receptor en el encabezado (Header) de cada mensaje que le mandas.
     */
    val ratchetPublicKey: String,

    /**
     * La última clave pública DH que recibiste de la otra persona.
     */
    val remoteRatchetPublicKey: String,

    /**
     * Contador de mensajes enviados.
     * Es el número correlativo (0, 1, 2, 3) que le pegas al mensaje para
     * que el receptor sepa en qué "paso" de la cadena simétrica debe descifrar.
     */
    val messageNumberSend: Int = 0,

    /**
     * Contador de mensajes recibidos.
     * Sirve para validar el orden y detectar si te saltaste algún mensaje que llegó desordenado por la red.
     */
    val messageNumberReceive: Int = 0,

    /**
     * ID del Prekey de un solo uso.
     * Al iniciar la charla con X3DH (Extended Triple Diffie-Hellman),
     * consumiste una clave temporal del otro usuario.
     * Guardas cuál fue para referencia del apretón de manos inicial.
     */
    val pendingOneTimePrekeyId: Int? = null,

    /**
     * La dirección anónima del One-Time Prekey sobre la cual iniciaste el primer mensaje
     * antes de que la sesión quede formalmente establecida en ambos lados.
     */
    val pendingOpkAddress: String? = null,

    val createdAt: Long,
    val updatedAt: Long
)