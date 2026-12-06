package com.streamchrome.android.cast

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DlnaParsersTest {

    @Test
    fun extractSsdpLocation_readsCaseInsensitiveHeader() {
        val packet = "HTTP/1.1 200 OK\r\nST: urn:schemas-upnp-org:service:AVTransport:1\r\nlocation: http://192.168.1.61:49152/description.xml\r\n\r\n"
        assertEquals("http://192.168.1.61:49152/description.xml", DlnaParsers.extractSsdpLocation(packet))
        assertNull(DlnaParsers.extractSsdpLocation("HTTP/1.1 200 OK\r\nSERVER: UPnP/1.0\r\n\r\n"))
    }

    @Test
    fun parseDeviceDescriptionXml_resolvesRelativeControlUrlAndFriendlyName() {
        val xml = """
            <root xmlns="urn:schemas-upnp-org:device-1-0">
              <device>
                <friendlyName>TV do Quarto</friendlyName>
                <serviceList>
                  <service>
                    <serviceType>urn:schemas-upnp-org:service:RenderingControl:1</serviceType>
                    <controlURL>/upnp/control/render</controlURL>
                  </service>
                  <service>
                    <serviceType>urn:schemas-upnp-org:service:AVTransport:1</serviceType>
                    <controlURL>/upnp/control/AVTransport1</controlURL>
                  </service>
                </serviceList>
              </device>
            </root>
        """.trimIndent()
        val dev = DlnaParsers.parseDeviceDescriptionXml("http://192.168.1.61:49152/description.xml", xml)
        assertNotNull(dev)
        assertEquals("TV do Quarto", dev?.name)
        assertEquals("192.168.1.61", dev?.host)
        assertEquals("http://192.168.1.61:49152/upnp/control/AVTransport1", dev?.avTransportUrl)
    }

    @Test
    fun parseDeviceDescriptionXml_returnsNullWithoutAvTransport() {
        val xml = """
            <root><device><friendlyName>Router</friendlyName><serviceList>
              <service><serviceType>urn:schemas-upnp-org:service:WANIPConnection:1</serviceType><controlURL>/ctl</controlURL></service>
            </serviceList></device></root>
        """.trimIndent()
        assertNull(DlnaParsers.parseDeviceDescriptionXml("http://192.168.1.1:5000/rootDesc.xml", xml))
    }

    @Test
    fun buildSetAvTransportSoap_escapesAmpersandsInSignedUrlAndTitle() {
        val soap = DlnaParsers.buildSetAvTransportSoap(
            streamUrl = "https://cdn.example.com/movie.mkv?token=abc&exp=999",
            title = "Tom & Jerry",
            mimeType = "video/x-matroska",
        )
        assertTrue(soap.contains("<CurrentURI>https://cdn.example.com/movie.mkv?token=abc&amp;exp=999</CurrentURI>"))
        assertTrue(soap.contains("Tom &amp;amp; Jerry"))
    }

    @Test
    fun inferVideoMimeType_detectsCommonFormats() {
        assertEquals("video/x-matroska", DlnaParsers.inferVideoMimeType("https://cdn.example.com/stream?id=1", "Movie.2160p.mkv"))
        assertEquals("application/x-mpegURL", DlnaParsers.inferVideoMimeType("https://cdn.example.com/master.m3u8?t=1", ""))
        assertEquals("video/mp4", DlnaParsers.inferVideoMimeType("https://cdn.example.com/video.mp4", ""))
    }
}
