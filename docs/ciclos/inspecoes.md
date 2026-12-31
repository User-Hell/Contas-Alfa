# Inspeções sem crédito de melhoria

- A v0.20.9 apresenta dois padrões no cadastro de produtos. ShoppingScreen cria o produto numa sequência de perguntas, com opções contextualizadas, criação de coleção na própria etapa e escolha de mídia ao fim. ShoppingEditor agrupa preço e nome, usa seletores segmentados e revela os dados menos frequentes sob Mais detalhes. A criação e a edição usam o mesmo vocabulário, com densidades diferentes. Usar o segundo padrão para edição e o primeiro para entrada guiada, sem esconder validações ou dados de uma operação.
- O assistente de lançamento reutiliza RegistrationWizard, mas o atraso de avanço, o espaço de correção e as escolhas condicionais diferem de Compras. O fluxo precisa voltar da revisão à forma de pagamento e ocultar os campos de crédito quando Pix é escolhido.
- A execução 52916017366 validou o checkpoint 4bcede2 antes das mudanças sistêmicas. Não serve como prova das alterações seguintes.
