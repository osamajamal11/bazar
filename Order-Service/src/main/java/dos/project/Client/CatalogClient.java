package dos.project.Client;
import dos.project.Model.CatalogBookInfo;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
@Component
public class CatalogClient {
 private final RestClient client;
 public CatalogClient(@Value("${catalog.base-url}") String base) {
  var f = new org.springframework.http.client.SimpleClientHttpRequestFactory();
  f.setConnectTimeout(3000); f.setReadTimeout(15000);
  client = RestClient.builder().baseUrl(base).requestFactory(f).build();
 }
 public CatalogBookInfo reserve(int id) {
  return client.post().uri("/api/catalog/reserve/{id}", id).retrieve().body(CatalogBookInfo.class);
 }
}
