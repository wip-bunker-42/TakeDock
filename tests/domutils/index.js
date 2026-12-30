// Cheerio's selector engine still imports the node predicates from domutils 3.
export * from 'domutils-modern';
export {
  isTag,
  isCDATA,
  isText,
  isComment,
  isDocument,
  hasChildren,
} from 'domhandler';
