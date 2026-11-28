package ua.naochno.app;

/** Curated educational overall equations; conditions are part of each model. */
final class ReactionCatalog {
    static final class Rule {
        final String a,b,condition; final int countA,countB; final String[] products,names; final int[] counts;
        Rule(String a,int ca,String b,int cb,String condition,String[] products,int[] counts,String[] names){this.a=a;countA=ca;this.b=b;countB=cb;this.condition=condition;this.products=products;this.counts=counts;this.names=names;}
    }
    private static Rule r(String a,int ca,String b,int cb,String note,String p,int cp,String pn){return new Rule(a,ca,b,cb,note,new String[]{p},new int[]{cp},new String[]{pn});}
    private static Rule r(String a,int ca,String b,int cb,String note,String p,int cp,String pn,String q,int cq,String qn){return new Rule(a,ca,b,cb,note,new String[]{p,q},new int[]{cp,cq},new String[]{pn,qn});}
    static final Rule[] RULES={
        r("H",1,"H",1,"Умовна модель утворення зв’язку","H₂",1,"Водень"),
        r("O",1,"O",1,"Умовна модель утворення зв’язку","O₂",1,"Кисень"),
        r("N",1,"N",1,"Умовна модель утворення зв’язку","N₂",1,"Азот"),
        r("Cl",1,"Cl",1,"Умовна модель утворення зв’язку","Cl₂",1,"Хлор"),
        r("H",1,"O",1,"Атомарна модель: утворюється радикал OH","OH",1,"Гідроксильний радикал"),
        r("OH",1,"H",1,"Умовна атомарна модель","H₂O",1,"Вода"),
        r("H₂",1,"O",1,"Умовна атомарна модель; виділяється енергія","H₂O",1,"Вода"),
        r("H",1,"Cl",1,"Умовна атомарна модель","HCl",1,"Гідроген хлорид"),
        r("C",1,"O",1,"Умовна атомарна модель","CO",1,"Карбон(II) оксид"),
        r("CO",1,"O",1,"Умовна атомарна модель","CO₂",1,"Карбон(IV) оксид"),
        r("O₂",1,"O",1,"Модель утворення озону; потрібне третє тіло для відведення енергії","O₃",1,"Озон"),
        r("H₂",1,"Cl₂",1,"На світлі; спрощене сумарне рівняння","HCl",2,"Гідроген хлорид"),
        r("Mg",2,"O₂",1,"За запалювання; спрощена модель горіння","MgO",2,"Магній оксид"),
        r("S",1,"O₂",1,"За запалювання; S — формульна одиниця сірки","SO₂",1,"Сульфур(IV) оксид"),
        r("C",1,"O₂",1,"Горіння за надлишку кисню","CO₂",1,"Карбон(IV) оксид"),
        r("Fe",1,"S",1,"За нагрівання; S — формульна одиниця сірки","FeS",1,"Ферум(II) сульфід"),
        r("HCl",1,"NaOH",1,"Водні розчини; нейтралізація","NaCl",1,"Натрій хлорид","H₂O",1,"Вода"),
        r("H₂SO₄",1,"NaOH",2,"Водні розчини; повна нейтралізація","Na₂SO₄",1,"Натрій сульфат","H₂O",2,"Вода"),
        r("Mg",1,"HCl",2,"Хлоридна кислота у водному розчині","MgCl₂",1,"Магній хлорид","H₂",1,"Водень"),
        r("Zn",1,"HCl",2,"Хлоридна кислота у водному розчині","ZnCl₂",1,"Цинк хлорид","H₂",1,"Водень"),
        r("Fe",1,"HCl",2,"Розбавлена хлоридна кислота","FeCl₂",1,"Ферум(II) хлорид","H₂",1,"Водень"),
        r("Zn",1,"H₂SO₄",1,"Розбавлена сульфатна кислота","ZnSO₄",1,"Цинк сульфат","H₂",1,"Водень"),
        r("Mg",1,"H₂SO₄",1,"Розбавлена сульфатна кислота","MgSO₄",1,"Магній сульфат","H₂",1,"Водень"),
        r("Fe",1,"CuSO₄",1,"Водний розчин купрум(II) сульфату","FeSO₄",1,"Ферум(II) сульфат","Cu",1,"Мідь"),
        r("Zn",1,"CuSO₄",1,"Водний розчин купрум(II) сульфату","ZnSO₄",1,"Цинк сульфат","Cu",1,"Мідь"),
        r("Cu",1,"AgNO₃",2,"Водний розчин; виділяється срібло","Cu(NO₃)₂",1,"Купрум(II) нітрат","Ag",2,"Срібло"),
        r("CuSO₄",1,"NaOH",2,"Водні розчини; Cu(OH)₂ випадає в осад","Cu(OH)₂↓",1,"Купрум(II) гідроксид","Na₂SO₄",1,"Натрій сульфат"),
        new Rule("CaCO₃",1,"HCl",2,"Водний розчин кислоти; виділяється CO₂",new String[]{"CaCl₂","H₂O","CO₂↑"},new int[]{1,1,1},new String[]{"Кальцій хлорид","Вода","Вуглекислий газ"})
    };
    static Rule find(String a,String b){for(Rule r:RULES)if((r.a.equals(a)&&r.b.equals(b))||(r.a.equals(b)&&r.b.equals(a)))return r;return null;}
}
