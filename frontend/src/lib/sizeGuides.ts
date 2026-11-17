import type { GuideKey } from './catalog'

export interface SizeGuide {
  kicker: string
  sub: string
  note: string
  head: string[]
  rows: string[][]
  tips: { title: string; body: string }[]
}

export const SIZE_GUIDES: Record<GuideKey, SizeGuide> = {
  top: {
    kicker: 'Roupas · parte de cima',
    sub: 'Camisetas, camisas, malhas, casacos e vestidos.',
    note: 'Modelagem regular.',
    head: ['Tamanho', 'Busto', 'Cintura', 'Quadril', 'Comprimento'],
    rows: [
      ['PP', '82–86', '64–68', '88–92', '66'],
      ['P', '87–91', '69–73', '93–97', '68'],
      ['M', '92–97', '74–79', '98–103', '70'],
      ['G', '98–104', '80–86', '104–110', '72'],
      ['GG', '105–112', '87–94', '111–118', '74'],
    ],
    tips: [
      { title: 'Busto', body: 'Passe a fita na parte mais larga do peito, por baixo dos braços.' },
      { title: 'Cintura', body: 'Meça a parte mais fina do tronco, acima do umbigo.' },
      { title: 'Quadril', body: 'Com os pés juntos, meça a parte mais larga do quadril.' },
    ],
  },
  bottom: {
    kicker: 'Roupas · calças',
    sub: 'Numeração brasileira de calças e saias.',
    note: 'Comprimento de entreperna: 80 cm.',
    head: ['Tamanho', 'Cintura', 'Quadril', 'Coxa'],
    rows: [
      ['36', '66–69', '90–93', '52'],
      ['38', '70–73', '94–97', '54'],
      ['40', '74–77', '98–101', '56'],
      ['42', '78–81', '102–105', '58'],
      ['44', '82–86', '106–110', '61'],
      ['46', '87–91', '111–115', '64'],
    ],
    tips: [
      { title: 'Cintura', body: 'Meça onde você costuma usar a calça, sem apertar a fita.' },
      { title: 'Quadril', body: 'Com os pés juntos, meça a parte mais larga do quadril.' },
      { title: 'Coxa', body: 'Meça a parte mais larga da coxa, logo abaixo da virilha.' },
    ],
  },
  shoes: {
    kicker: 'Calçados',
    sub: 'Compare o comprimento do seu pé com a tabela.',
    note: 'Forma normal; para pés largos, escolha um número acima.',
    head: ['BR', 'EUA', 'EUR', 'Pé (cm)'],
    rows: [
      ['35', '5', '36', '22,8'],
      ['36', '6', '37', '23,5'],
      ['37', '6,5', '38', '24,2'],
      ['38', '7,5', '39', '24,9'],
      ['39', '8', '40', '25,6'],
      ['40', '9', '41', '26,3'],
      ['41', '9,5', '42', '27,0'],
      ['42', '10,5', '43', '27,7'],
      ['43', '11', '44', '28,4'],
    ],
    tips: [
      { title: 'Papel no chão', body: 'Coloque uma folha encostada na parede e pise com o calcanhar na parede.' },
      { title: 'Marque', body: 'Marque a ponta do dedo mais longo e meça até a borda do papel.' },
      { title: 'Final do dia', body: 'Meça à tarde, quando os pés estão um pouco mais inchados.' },
    ],
  },
  hat: {
    kicker: 'Chapéus',
    sub: 'Circunferência da cabeça.',
    note: '',
    head: ['Tamanho', 'Circunferência', 'Ajuste'],
    rows: [
      ['P', '54–55', 'Justo'],
      ['M', '56–57', 'Regular'],
      ['G', '58–59', 'Folgado'],
    ],
    tips: [
      { title: 'Posição', body: 'Passe a fita cerca de 1 cm acima das sobrancelhas e orelhas.' },
      { title: 'Firmeza', body: 'Mantenha a fita firme, mas sem apertar.' },
      { title: 'Arredonde', body: 'Se ficar entre dois tamanhos, escolha o maior.' },
    ],
  },
}
