package android.net

import android.os.Parcel

class TestUri(
    private val raw: String = "content://zenkit.test/doc",
) : Uri() {
    override fun buildUpon(): Uri.Builder? = null

    override fun getAuthority(): String? = "zenkit.test"

    override fun getEncodedAuthority(): String? = "zenkit.test"

    override fun getEncodedFragment(): String? = null

    override fun getEncodedPath(): String? = "/doc"

    override fun getEncodedQuery(): String? = null

    override fun getEncodedSchemeSpecificPart(): String? = "//zenkit.test/doc"

    override fun getEncodedUserInfo(): String? = null

    override fun getFragment(): String? = null

    override fun getHost(): String? = "zenkit.test"

    override fun getLastPathSegment(): String? = "doc"

    override fun getPath(): String? = "/doc"

    override fun getPathSegments(): MutableList<String> = mutableListOf("doc")

    override fun getPort(): Int = -1

    override fun getQuery(): String? = null

    override fun getScheme(): String? = "content"

    override fun getSchemeSpecificPart(): String? = "//zenkit.test/doc"

    override fun getUserInfo(): String? = null

    override fun isHierarchical(): Boolean = true

    override fun isRelative(): Boolean = false

    override fun describeContents(): Int = 0

    override fun writeToParcel(dest: Parcel, flags: Int) = Unit

    override fun toString(): String = raw
}
