package com.datapublicm.zcast;
import java.net.*;
import java.io.*;
public class DlnaTest {
 static void check(boolean x){if(!x)throw new AssertionError();}
 public static void main(String[] a)throws Exception{
  check(Dlna.header("HTTP/1.1 200 OK\r\nLOCATION: http://192.168.1.20:8000/desc.xml\r\n","Location").contains("192.168.1.20"));
  InetAddress peer=InetAddress.getByName("192.168.1.20");
  URL url=new URL("http://192.168.1.20:8000/desc.xml");
  String xml="<root xmlns='urn:schemas-upnp-org:device-1-0'><device><deviceType>urn:schemas-upnp-org:device:MediaRenderer:1</deviceType><friendlyName>TV de prueba</friendlyName><UDN>uuid:1</UDN><serviceList><service><serviceType>urn:schemas-upnp-org:service:AVTransport:1</serviceType><controlURL>/av</controlURL></service><service><serviceType>urn:schemas-upnp-org:service:RenderingControl:1</serviceType><controlURL>/rc</controlURL></service></serviceList></device></root>";
  Dlna.Device d=Dlna.parse(url,peer,new ByteArrayInputStream(xml.getBytes("UTF-8")));check(d!=null&&d.name.equals("TV de prueba")&&d.av.getPath().equals("/av")&&d.rc.getPath().equals("/rc"));
  check(Dlna.parse(url,peer,new ByteArrayInputStream("<root><device><deviceType>urn:dial-multiscreen-org:device:dial:1</deviceType><friendlyName>DIAL only</friendlyName></device></root>".getBytes("UTF-8")))==null);
  check(!Dlna.safe(new URL("http://192.168.1.21/desc"),peer));check(Dlna.seconds("01:02:03")==3723000);check(Dlna.time(3723000).equals("01:02:03"));check(Dlna.escape("<&").equals("&lt;&amp;"));System.out.println("DLNA description, endpoint validation and time passed");
 }
}
