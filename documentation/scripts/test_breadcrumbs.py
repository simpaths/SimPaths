"""Breadcrumb hierarchy, index pages and deployment-relative URLs."""
from pathlib import Path
from types import SimpleNamespace as NS
import unittest
from jinja2 import Environment, FileSystemLoader, select_autoescape


class BreadcrumbTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        env = Environment(loader=FileSystemLoader(Path(__file__).resolve().parents[1] / "overrides"),
                          autoescape=select_autoescape(["html"]))
        env.filters["url"] = lambda url: "/preview/" + url
        cls.template = env.get_template("partials/breadcrumbs.html")

    def render(self, url="developer-guide/jasmine/model-and-schedule/", hide=()):
        docs = NS(title="Documentation", children=[NS(is_page=True, is_index=True, url="documentation/")], parent=None)
        developer = NS(title="Developer Guide", children=[NS(is_page=True, is_index=True, url="developer-guide/")], parent=docs)
        jasmine = NS(title="JAS-mine Architecture", children=[NS(is_page=True, is_index=True, url="developer-guide/jasmine/")], parent=developer)
        return self.template.render(page=NS(is_homepage=False, url=url, meta={"hide": hide}, ancestors=[jasmine, developer, docs]))

    def test_parent_sections_follow_root_to_leaf_order_and_deployment_prefix(self):
        html = self.render()
        self.assertLess(html.index('>Documentation</a>'), html.index('>Developer Guide</a>'))
        self.assertLess(html.index('>Developer Guide</a>'), html.index('>JAS-mine Architecture</a>'))
        self.assertIn('href="/preview/developer-guide/jasmine/"', html)
        self.assertEqual(html.count('aria-hidden="true"'), 2)

    def test_section_index_is_not_its_own_parent(self):
        html = self.render(url="developer-guide/jasmine/")
        self.assertNotIn('>JAS-mine Architecture</a>', html)
        self.assertEqual(html.count('<a '), 2)

    def test_hidden_home_and_shallow_pages_have_no_breadcrumb(self):
        self.assertNotIn('<nav', self.render(hide=['breadcrumb']))
        for page in (None, NS(is_homepage=True), NS(is_homepage=False, url="research/", meta={}, ancestors=[])):
            self.assertNotIn('<nav', self.template.render(page=page))

    def test_a_section_without_an_index_never_links_to_its_first_child(self):
        root = NS(title="Documentation", children=[NS(is_page=True, is_index=True, url="documentation/")], parent=None)
        section = NS(title='Examples & <notes>', children=[NS(is_page=True, is_index=False, url="examples/first/")], parent=root)
        html = self.template.render(page=NS(is_homepage=False, url="examples/second/", meta={}, ancestors=[section, root]))
        self.assertIn('Examples &amp; &lt;notes&gt;', html)
        self.assertNotIn('examples/first/', html)


if __name__ == '__main__':
    unittest.main()
