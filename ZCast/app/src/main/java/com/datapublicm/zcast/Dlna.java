package com.datapublicm.zcast;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;
final class Dlna {
 static final String AV="urn:schemas-upnp-org:service:AVTransport:", RC="urn:schemas-upnp-org:service:RenderingControl:";
 static final class Device {final String id,name;final URL av,rc;final String avType,rcType;Device(String i,String n,URL a,URL r,String at,String rt){id=i;name=n;av=a;rc=r;avType=at;rcType=rt;}}
 static String header(String s,String key){for(String l:s.split("\\r?\\n")){int i=l.indexOf(':');if(i>0&&l.substring(0,i).trim().equalsIgnoreCase(key))return l.substring(i+1).trim();}return "";}
 static boolean safe(URL u,InetAddress peer){try{return "http".equals(u.getProtocol())&&u.getUserInfo()==null&&InetAddress.getByName(u.getHost()).equals(peer)&&!peer.isLoopbackAddress()&&(peer.isSiteLocalAddress()||peer.isLinkLocalAddress());}catch(Exception e){return false;}}
 static Document xml(InputStream in)throws Exception{byte[] bytes=read(in);String raw=new String(bytes,StandardCharsets.UTF_8);if(raw.toUpperCase(Locale.ROOT).contains("<!DOCTYPE")||raw.toUpperCase(Locale.ROOT).contains("<!ENTITY")||raw.indexOf(0)>=0)throw new IOException("XML no permitido");DocumentBuilderFactory f=DocumentBuilderFactory.newInstance();f.setNamespaceAware(true);javax.xml.parsers.DocumentBuilder builder=f.newDocumentBuilder();builder.setEntityResolver((publicId,systemId)->{throw new org.xml.sax.SAXException("Entidad externa no permitida");});return builder.parse(new ByteArrayInputStream(bytes));}
 static String val(Node n,String key){if(!(n instanceof Element))return "";NodeList x=((Element)n).getElementsByTagNameNS("*",key);return x.getLength()==0?"":x.item(0).getTextContent().trim();}
 static List<Element> children(Node n,String key){List<Element> out=new ArrayList<>();for(Node c=n.getFirstChild();c!=null;c=c.getNextSibling())if(c instanceof Element&&(key.equals(c.getLocalName())||key.equals(c.getNodeName())))out.add((Element)c);return out;}
 static String direct(Node n,String key){List<Element> nodes=children(n,key);return nodes.isEmpty()?"":nodes.get(0).getTextContent().trim();}
 static List<Device> parseDevices(URL location,InetAddress peer,InputStream body)throws Exception{
  Document d=xml(body);List<Device> result=new ArrayList<>();URL base=location;String urlBase=direct(d.getDocumentElement(),"URLBase");if(!urlBase.isEmpty())try{URL declared=new URL(location,urlBase);if(safe(declared,peer))base=declared;}catch(MalformedURLException ignored){}
  NodeList nodes=d.getElementsByTagNameNS("*","device");for(int i=0;i<nodes.getLength();i++){Node dev=nodes.item(i);if(!direct(dev,"deviceType").contains(":device:MediaRenderer:"))continue;URL av=null,rc=null;String at="",rt="";
   for(Element list:children(dev,"serviceList"))for(Element service:children(list,"service")){String t=direct(service,"serviceType"),p=direct(service,"controlURL");if(p.isEmpty())continue;try{URL u=new URL(base,p);if(!safe(u,peer))continue;if(t.startsWith(AV)){av=u;at=t;}if(t.startsWith(RC)){rc=u;rt=t;}}catch(MalformedURLException ignored){}}
   if(av!=null){String id=direct(dev,"UDN"),name=direct(dev,"friendlyName");result.add(new Device(id.isEmpty()?av.toString():id,name.isEmpty()?"Televisor DLNA":name,av,rc,at,rt));}
  }return result;
 }
 static Device parse(URL location,InetAddress peer,InputStream body)throws Exception{List<Device> devices=parseDevices(location,peer,body);return devices.isEmpty()?null:devices.get(0);}
 static byte[] read(InputStream in)throws IOException{ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[8192];for(int n;(n=in.read(b))!=-1;){out.write(b,0,n);if(out.size()>1048576)throw new IOException("Respuesta DLNA demasiado grande");}return out.toByteArray();}
 static final String[] SEARCH_TYPES={"urn:schemas-upnp-org:device:MediaRenderer:1","urn:schemas-upnp-org:device:MediaRenderer:2","urn:schemas-upnp-org:service:AVTransport:1","ssdp:all"};
 interface ConnectionFactory {HttpURLConnection open(URL url)throws IOException;}
 static List<Device> discover()throws Exception{try(DatagramSocket socket=new DatagramSocket()){return discover(socket,new InetSocketAddress("239.255.255.250",1900),5500,u->(HttpURLConnection)u.openConnection());}}
 static List<Device> discover(DatagramSocket socket,InetSocketAddress destination,int timeout,ConnectionFactory connections)throws Exception{
  Map<String,Device> found=new LinkedHashMap<>();Map<String,Map.Entry<URL,InetAddress>> locations=new LinkedHashMap<>();socket.setSoTimeout(300);long start=System.nanoTime(),end=start+timeout*1000000L,next=start;
  while(System.nanoTime()<end&&locations.size()<64){if(System.nanoTime()>=next){for(String type:SEARCH_TYPES){byte[] query=("M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\nST: "+type+"\r\n\r\n").getBytes(StandardCharsets.US_ASCII);socket.send(new DatagramPacket(query,query.length,destination));}next=System.nanoTime()+1800000000L;}
   try{byte[] buf=new byte[16384];DatagramPacket reply=new DatagramPacket(buf,buf.length);socket.receive(reply);String h=header(new String(buf,0,reply.getLength(),StandardCharsets.UTF_8),"location");if(!h.isEmpty()){URL u=new URL(h);if(safe(u,reply.getAddress()))locations.putIfAbsent(u.toExternalForm(),new AbstractMap.SimpleImmutableEntry<>(u,reply.getAddress()));}}catch(SocketTimeoutException|MalformedURLException ignored){}
  }
  java.util.concurrent.ExecutorService pool=java.util.concurrent.Executors.newFixedThreadPool(6);try{List<java.util.concurrent.Callable<List<Device>>> jobs=new ArrayList<>();for(Map.Entry<URL,InetAddress> e:locations.values())jobs.add(()->{try{HttpURLConnection c=connections.open(e.getKey());c.setConnectTimeout(2200);c.setReadTimeout(2200);c.setInstanceFollowRedirects(false);try(InputStream in=c.getInputStream()){return parseDevices(e.getKey(),e.getValue(),in);}finally{c.disconnect();}}catch(Exception ignored){return Collections.emptyList();}});
   for(java.util.concurrent.Future<List<Device>> f:pool.invokeAll(jobs,12,java.util.concurrent.TimeUnit.SECONDS))if(!f.isCancelled())try{for(Device d:f.get())found.put(d.id+"|"+d.av.getHost(),d);}catch(java.util.concurrent.ExecutionException ignored){}
  }finally{pool.shutdownNow();}return new ArrayList<>(found.values());
 }
 static String escape(String s){return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&apos;");}
 static Document call(URL url,String service,String action,String args)throws Exception{if(url==null)throw new IOException("El televisor no ofrece este control");HttpURLConnection c=(HttpURLConnection)url.openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(3500);c.setReadTimeout(4000);c.setDoOutput(true);c.setRequestMethod("POST");c.setRequestProperty("Content-Type","text/xml; charset=utf-8");c.setRequestProperty("SOAPACTION","\""+service+"#"+action+"\"");String body="<?xml version=\"1.0\"?><s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\"><s:Body><u:"+action+" xmlns:u=\""+service+"\"><InstanceID>0</InstanceID>"+args+"</u:"+action+"></s:Body></s:Envelope>";try{try(OutputStream out=c.getOutputStream()){out.write(body.getBytes(StandardCharsets.UTF_8));}try(InputStream in=c.getInputStream()){return xml(new ByteArrayInputStream(read(in)));}}finally{c.disconnect();}}
 static void play(Device d,String url,String type)throws Exception{String cls=type.startsWith("audio/")?"object.item.audioItem.musicTrack":type.startsWith("image/")?"object.item.imageItem.photo":"object.item.videoItem";String metadata="<DIDL-Lite xmlns=\"urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/\" xmlns:dc=\"http://purl.org/dc/elements/1.1/\" xmlns:upnp=\"urn:schemas-upnp-org:metadata-1-0/upnp/\"><item id=\"0\" parentID=\"-1\" restricted=\"1\"><dc:title>ZCast</dc:title><upnp:class>"+cls+"</upnp:class><res protocolInfo=\"http-get:*:"+escape(type)+":*\">"+escape(url)+"</res></item></DIDL-Lite>";call(d.av,d.avType,"SetAVTransportURI","<CurrentURI>"+escape(url)+"</CurrentURI><CurrentURIMetaData>"+escape(metadata)+"</CurrentURIMetaData>");control(d,"Play","<Speed>1</Speed>");}
 static void control(Device d,String action,String args)throws Exception{call(d.av,d.avType,action,args);}
 static long seconds(String t){try{String[] p=t.split(":");return (Long.parseLong(p[0])*3600+Long.parseLong(p[1])*60+(long)Double.parseDouble(p[2]))*1000;}catch(Exception e){return 0;}}
 static String time(long ms){long s=Math.max(0,ms/1000);return String.format(Locale.ROOT,"%02d:%02d:%02d",s/3600,s/60%60,s%60);}
 static long[] position(Device d)throws Exception{Document p=call(d.av,d.avType,"GetPositionInfo","");Document t=call(d.av,d.avType,"GetTransportInfo","");return new long[]{seconds(val(p.getDocumentElement(),"RelTime")),seconds(val(p.getDocumentElement(),"TrackDuration")),"PLAYING".equals(val(t.getDocumentElement(),"CurrentTransportState"))?1:0};}
 static void volume(Device d,int v)throws Exception{call(d.rc,d.rcType,"SetVolume","<Channel>Master</Channel><DesiredVolume>"+v+"</DesiredVolume>");}
}
