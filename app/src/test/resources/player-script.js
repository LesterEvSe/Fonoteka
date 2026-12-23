var _yt_player={};(function(g){var window=this;/*
 A very small copy of the shape of YouTube's player script. "n" is reversed and gets "-ok".
 A signature loses its first letter.
*/
var Link,open;
Link=function(address){this.values={};var parts=address.split("?")[1].split("&");for(var i=0;i<parts.length;i++){var pair=parts[i].split("=");this.values[pair[0]]=pair[1]}};
Link.prototype.get=function(name){return this.values[name]};
Link.prototype.set=function(name,value){this.values[name]=value};
Link.prototype.clone=function(){return this};
Link.prototype.xK=function(){if(this.values.n)this.values.n=this.values.n.split("").reverse().join("")+"-ok"};
open=function(a,b,c){a=new Link(a);a.set("alr","yes");c&&(c=decodeURIComponent(c).substring(1),a.set(b,encodeURIComponent(c)));return a};
g.config={signatureTimestamp:20802};document.title;navigator.userAgent;location.hostname.split(".");
})(_yt_player);
