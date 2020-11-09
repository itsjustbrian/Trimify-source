package app.web.trimifymusic.billingrepo

/**
 * This class is an addendum. It shouldn't really be here: it should be on the secure server. But if
 * a secure server does not exist, it's still good to check the signature of the purchases coming
 * from Google Play. At the very least, it will combat man-in-the-middle attacks. Putting it
 * on the server would provide the additional protection against hackers who may
 * decompile/rebuild the app.
 *
 * Sigh... All sorts of attacks can befall your app, website, or platform. So when it comes to
 * implementing security measures, you have to be realistic and judicious so that user experience
 * does not suffer needlessly. And you should analyze that the money you will save (minus cost of labor)
 * by implementing security measure X is greater than the money you would lose if you don't
 * implement X. Talk to a UX designer if you find yourself obsessing over security.
 *
 * The good news is, in implementing [BillingRepository], a number of measures is taken to help
 * prevent fraudulent activities in your app. We don't just focus on tech savvy hackers, but also
 * on fraudulent users who may want to exploit loopholes. Just to name an obvious case:
 * triangulation using Google Play, your secure server, and a local cache helps against non-techie
 * frauds.
 */
import android.text.TextUtils
import android.util.Base64
import timber.log.Timber
import java.io.IOException
import java.math.BigInteger
import java.security.*
import java.security.spec.InvalidKeySpecException
import java.security.spec.X509EncodedKeySpec

/**
 * Security-related methods. For a secure implementation, all of this code should be implemented on
 * a server that communicates with the application on the device.
 */
object Security {
    private val TAG = "IABUtil/Security"
    private val KEY_FACTORY_ALGORITHM = "RSA"
    private val SIGNATURE_ALGORITHM = "SHA1withRSA"

    /**
     * BASE_64_ENCODED_PUBLIC_KEY should be YOUR APPLICATION'S PUBLIC KEY
     * (that you got from the Google Play developer console, usually under Services & APIs tab).
     * This is not your developer public key, it's the *app-specific* public key.
     *
     * Just like everything else in this class, this public key should be kept on your server.
     * But if you don't have a server, then you should obfuscate your app so that hackers cannot
     * get it. If you cannot afford a sophisticated obfuscator, instead of just storing the entire
     * literal string here embedded in the program,  construct the key at runtime from pieces or
     * use bit manipulation (for example, XOR with some other string) to hide
     * the actual key.  The key itself is not secret information, but we don't
     * want to make it easy for an attacker to replace the public key with one
     * of their own and then fake messages from the server.
     */

    val BASE_64_ENCODED_PUBLIC_KEY = "\u09D0\u09D4\u09D4য়\u09D4৷ড়\u09D3য়৺৶৬৵৶৴\u09DAত৪ভয়ড়ৌ\u09D8\u09DBড়ড়\u09D2\u09DEড়ৌথড়\u09D0\u09D4\u09D4য়\u09DE৺\u09D6\u09DEড়ৌ\u09D8ড়৮৶\u09D3\u09D2\u09CFৗভম\u09D4ৈ৶\u09FE\u09D2\u09D0লয়\u09CA\u09DB৵৬য\u09D6্\u09E4ত\u09D1৯\u09FC৭ফ\u09E4\u09DAনব৻৶্৬১প\u09FC\u09DE\u09D3\u09D6\u09C9\u09D2ৰ\u09C9\u09D6ভ৶\u09D5৭ফ৫ত\u09DBভমলৎ৸\u09FF\u09D4৲\u09DB\u09FCয়৷\u09D6ম\u09D9৳ৗৱৈৄ৪\u09C5\u09E4৯ত৩\u09D5৳\u09D8৫\u09FE১ৎ\u09DE\u09D2ন৷\u09D2৫\u09D6ন৻\u09A9৹\u09CF\u09DE\u09CF\u09D2ৱ৻থৌ\u09FEফ\u09DB\u09A9্ফ১\u09E4\u09CAনয়৳্ৱ৶৹য়৴য়৪\u09D3ফশ৲৹\u09DA৩ৄ\u09DBৱ\u09E5্৵৷োয়ভ৵৮\u09DE৭\u09DEে৩৻৶\u09D2\u09D3োপভথৄৎৌোপ৮ৄশ২\u09D0\u09E5ফ৺৯\u09D0৩ৰ৩\u09D9৭\u09DE\u09D1ৗয়১ৱ\u09A9ে\u09D4৪ৎ্\u09DA\u09CFৰ\u09D4৹\u09D8৯প\u09D2৯\u09D0\u09E5শথৈ\u09E5মৗ৸৪\u09FC৷\u09CA৷ৱ৮\u09D2\u09DE\u09E5৪৻৴৴থ\u09FFৗ৬৪৪৵৯৸\u09D9ো\u09D3\u09D6৳মৌলভ\u09CF\u09CF৮ভ৶২\u09D5\u09C9\u09CF\u09DBবে\u09D3\u09E5৮\u09D5\u09FE\u09D1৴৷\u09DB\u09D0নম১লথ\u09D0\u09D8\u09C9২৵৸৮\u09FC৪৴ৈ\u09FF\u09D1\u09D4\u09D4৲\u09FFৗ\u09D0৭ল\u09C9\u09C5\u09FC\u09D4৩২্্৷ৈ৳\u09DE৫ড়৲লত\u09D6ৄপ\u09DAমোশয৵\u09D5৲\u09DA৸\u09D8\u09D2৷৻৪ৈৌ৯\u09DA\u09D2৸শ৪য়৮\u09D5\u09E4ম\u09CF৪\u09D4\u09D9ড়ৌড়য়"

    fun stringTransform(s: String, i: Int): String {
        val chars = s.toCharArray()
        for (j in chars.indices) {
            chars[j] = chars[j].toInt().xor(i).toChar()
        }
        return String(chars)
    }

    /**
     * Verifies that the data was signed with the given signature
     *
     * @param base64PublicKey the base64-encoded public key to use for verifying.
     * @param signedData the signed JSON string (signed, not encrypted)
     * @param signature the signature for the data, signed with the private key
     * @throws IOException if encoding algorithm is not supported or key specification
     * is invalid
     */
    @Throws(IOException::class)
    fun verifyPurchase(base64PublicKey: String, signedData: String, signature: String): Boolean {
        if ((TextUtils.isEmpty(signedData) || TextUtils.isEmpty(base64PublicKey)
                        || TextUtils.isEmpty(signature))
        ) {
            Timber.d("Purchase verification failed: missing data.")
            return false
        }
        val key = generatePublicKey(base64PublicKey)
        return verify(key, signedData, signature)
    }

    /**
     * Generates a PublicKey instance from a string containing the Base64-encoded public key.
     *
     * @param encodedPublicKey Base64-encoded public key
     * @throws IOException if encoding algorithm is not supported or key specification
     * is invalid
     */
    @Throws(IOException::class)
    private fun generatePublicKey(encodedPublicKey: String): PublicKey {
        try {
            val decodedKey = Base64.decode(encodedPublicKey, Base64.DEFAULT)
            val keyFactory = KeyFactory.getInstance(KEY_FACTORY_ALGORITHM)
            return keyFactory.generatePublic(X509EncodedKeySpec(decodedKey))
        } catch (e: NoSuchAlgorithmException) {
            // "RSA" is guaranteed to be available.
            throw RuntimeException(e)
        } catch (e: InvalidKeySpecException) {
            val msg = "Invalid key specification: $e"
            Timber.d(msg)
            throw IOException(msg)
        }
    }

    /**
     * Verifies that the signature from the server matches the computed signature on the data.
     * Returns true if the data is correctly signed.
     *
     * @param publicKey public key associated with the developer account
     * @param signedData signed data from server
     * @param signature server signature
     * @return true if the data and signature match
     */
    private fun verify(publicKey: PublicKey, signedData: String, signature: String): Boolean {
        val signatureBytes: ByteArray
        try {
            signatureBytes = Base64.decode(signature, Base64.DEFAULT)
        } catch (e: IllegalArgumentException) {
            Timber.d("Base64 decoding failed.")
            return false
        }
        try {
            val signatureAlgorithm = Signature.getInstance(SIGNATURE_ALGORITHM)
            signatureAlgorithm.initVerify(publicKey)
            signatureAlgorithm.update(signedData.toByteArray())
            if (!signatureAlgorithm.verify(signatureBytes)) {
                Timber.d("Signature verification failed...")
                return false
            }
            return true
        } catch (e: NoSuchAlgorithmException) {
            // "RSA" is guaranteed to be available.
            throw RuntimeException(e)
        } catch (e: InvalidKeyException) {
            Timber.d("Invalid key specification.")
        } catch (e: SignatureException) {
            Timber.d("Signature exception.")
        }
        return false
    }
}