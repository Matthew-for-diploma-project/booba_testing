package edu.lab.testing;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.StringReader;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;

/** Проверка локатора на вложенных таблицах макета LiteCart, без браузера. */
class LitecartRowLocatorTest {
    private static final String LAYOUT = """
        <html><body><table><tr id="layout-row">
          <td id="sidebar">Menu</td><td id="content">
            <table class="dataTable"><tr id="canada-row">
              <td>Select</td><td>Enabled</td><td>38</td><td>CA</td>
              <td><a id="canada-link" href="?country_code=CA">Canada</a></td><td>13</td><td>Edit</td>
            </tr></table>
            <table id="table-zones">
              <tr><td><input type="hidden" name="zones[1][code]" value="AB"/></td>
                  <td><input type="hidden" name="zones[1][name]" value="Alberta"/></td></tr>
              <tr><td><input type="hidden" id="quebec-code" name="zones[2][code]" value="QC"/></td>
                  <td><input type="hidden" name="zones[2][name]" value="Québec"/></td></tr>
            </table>
          </td>
        </tr></table></body></html>
        """;

    @Test void countryCountUsesTheCountryRowInsteadOfTheLayoutRow() throws Exception {
        Document document = document();
        Node link = node("//*[@id='canada-link']", document);
        Node row = node(LitecartListsTest.NEAREST_ROW_XPATH, link);
        assertEquals("canada-row", row.getAttributes().getNamedItem("id").getNodeValue());
        assertEquals("13", node("./td[6]", row).getTextContent());
    }

    @Test void zoneNameBelongsToTheMatchingCode() throws Exception {
        Document document = document();
        Node code = node("//*[@id='quebec-code']", document);
        Node row = node(LitecartListsTest.NEAREST_ROW_XPATH, code);
        Node name = node(".//input[@type='hidden' and contains(@name,'[name]')]", row);
        assertEquals("Québec", name.getAttributes().getNamedItem("value").getNodeValue());
    }

    private Document document() throws Exception {
        return DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(new InputSource(new StringReader(LAYOUT)));
    }

    private Node node(String expression, Node context) throws Exception {
        return (Node) XPathFactory.newInstance().newXPath().evaluate(expression, context, XPathConstants.NODE);
    }
}
